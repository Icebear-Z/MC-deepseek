package com.example.sptest.client.alt;

import com.example.sptest.client.mixin.MinecraftClientAccessor;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_10185;
import net.minecraft.class_310;
import net.minecraft.class_636;
import net.minecraft.class_638;
import net.minecraft.class_743;
import net.minecraft.class_746;

public final class AltBaritoneManager {
   private static final Map<String, AltBaritoneManager.Bot> BOTS = new ConcurrentHashMap<>();
   private static int tickCounter;

   private AltBaritoneManager() {
   }

   public static boolean isAvailable() {
      return AltBaritoneManager.Api.present;
   }

   public static boolean isControlling(AltSession session) {
      return session != null && isControlling(session.getName());
   }

   public static boolean isControlling(String name) {
      AltBaritoneManager.Bot bot = BOTS.get(key(name));
      return bot != null && bot.controlling;
   }

   public static AltSession altForContext(Object context) {
      if (context == null) {
         return null;
      } else {
         for (AltBaritoneManager.Bot bot : BOTS.values()) {
            if (bot.context == context) {
               AltSession session = bot.session;
               if (session != null && session.getPlayer() != null && session.getWorld() != null) {
                  return session;
               }
            }
         }

         return null;
      }
   }

   public static void stopPrimaryTask() {
      if (AltBaritoneManager.Api.present && AltBaritoneManager.Api.PRIMARY != null) {
         try {
            Object commandManager = AltBaritoneManager.Api.GET_CMD.invoke(AltBaritoneManager.Api.PRIMARY);
            AltBaritoneManager.Api.CMD_EXECUTE.invoke(commandManager, "stop");
         } catch (Throwable var1) {
            System.err.println("[Sptest-Baritone] 停止主号 Baritone 任务失败: " + var1.getMessage());
         }
      }
   }

   public static String execute(String altName, String rawCommand) {
      return execute(altName, AltManager.getSession(altName), rawCommand, null);
   }

   public static boolean startAiGoto(AltSession session, Object owner, int x, int y, int z) {
      return startAiTask(session, owner, "goto " + x + " " + y + " " + z);
   }

   public static boolean startAiMine(AltSession session, Object owner, String block) {
      if (block == null || !block.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
         return false;
      }
      return startAiTask(session, owner, "mine " + block);
   }

   private static boolean startAiTask(AltSession session, Object owner, String command) {
      if (session == null || owner == null || !session.canUseAiControls()) {
         return false;
      }
      AltBaritoneManager.Bot bot = BOTS.get(key(session.getName()));
      if (bot != null && bot.controlling) {
         return false;
      }
      execute(session.getName(), session, command, owner);
      return isAiControlling(session, owner);
   }

   public static boolean isAiControlling(AltSession session, Object owner) {
      AltBaritoneManager.Bot bot = BOTS.get(key(session.getName()));
      return owner != null && bot != null && bot.session == session && bot.controlling && bot.aiOwner == owner;
   }

   public static void stopAiTask(AltSession session, Object owner) {
      if (!isAiControlling(session, owner)) {
         return;
      }
      AltBaritoneManager.Bot bot = BOTS.get(key(session.getName()));
      stopAiTask(bot, session);
   }

   private static void stopAiTask(AltBaritoneManager.Bot bot, AltSession session) {
      if (session.isReady() && bot.world == session.getWorld()) {
         runWithAlt(class_310.method_1551(), session, () -> {
            try {
               bot.executeCommand("stop");
            } catch (ReflectiveOperationException e) {
               throw new IllegalStateException(e);
            }
         });
         releaseTask(bot, session);
      } else {
         // Don't bind an old skill to the new world or a replacement session.
         bot.close();
         BOTS.remove(bot.key, bot);
      }
   }

   private static String execute(String altName, AltSession session, String rawCommand, Object aiOwner) {
      if (!AltBaritoneManager.Api.present) {
         return "未安装 Baritone（需要 baritone-api-fabric）";
      } else {
         if (session != null && session.getState() == AltSession.State.PLAYING && session.isReady()) {
            String command = normalizeCommand(rawCommand);
            if (command.isEmpty()) {
               return "Baritone 任务不能为空";
            } else {
               boolean stop = isStopCommand(command);
               if (aiOwner == null && !stop) {
                  session.aiContainers().beforeOtherInteraction();
               }
               String key = key(altName);
               AltBaritoneManager.Bot bot = BOTS.get(key);
               if (bot != null && bot.session != session) {
                  bot.close();
                  BOTS.remove(key, bot);
                  bot = null;
               }
               if (bot != null && bot.aiOwner != null) {
                  // Manual commands can take over, but a delayed AI cancellation cannot stop them.
                  stopAiTask(bot, session);
                  bot = BOTS.get(key);
               }
               if (bot == null) {
                  if (stop) {
                     return "小号 " + altName + " 当前没有 Baritone 任务";
                  }

                  Object instance = AltBaritoneManager.Api.createBot();
                  if (instance == null) {
                     return "创建小号 Baritone 实例失败";
                  }

                  try {
                     bot = new AltBaritoneManager.Bot(key, instance);
                  } catch (Throwable var10) {
                     System.err.println("[Sptest-Baritone] 初始化小号实例失败: " + var10);
                     return "初始化小号 Baritone 失败: " + var10.getMessage();
                  }

                  BOTS.put(key, bot);
               }

               bot.session = session;
               if (bot.world != session.getWorld()) {
                  AltBaritoneManager.Bot initBot = bot;
                  runWithAlt(class_310.method_1551(), session, () -> initBot.initWorld(session));
               }

               if (!stop && !bot.worldReady) {
                  return "小号 " + altName + " 的世界尚未就绪";
               } else {
                  if (!stop) {
                     session.setViewDistance(8);
                  }

                  AltBaritoneManager.Bot target = bot;
                  boolean[] ok = new boolean[]{false};
                  runWithAlt(class_310.method_1551(), session, () -> {
                     try {
                        if (aiOwner == null && !stop) {
                           // Baritone recognizes commands by the first whitespace-delimited token.
                           String commandName = command.split("\\s", 2)[0];
                           if (AltBaritoneManager.Api.CMD_GET.invoke(target.commandManager, commandName) == null) {
                              return;
                           }
                           // Also preserve teleport for Baritone's other stop commands.
                           if (!commandName.equalsIgnoreCase("c") && !commandName.equalsIgnoreCase("forcecancel")) {
                              session.cancelAiTeleport();
                           }
                        }
                        ok[0] = target.executeCommand(command);
                     } catch (Throwable var4x) {
                        throw new RuntimeException(var4x);
                     }
                  });
                  class_746 player = session.getPlayer();
                  if (stop) {
                     bot.controlling = false;
                     bot.aiOwner = null;
                     bot.idleTicks = 0;
                     session.stopSprinting();
                     session.setViewDistance(2);
                     if (player != null) {
                        player.field_3913 = new class_743(class_310.method_1551().field_1690);
                        player.field_3913.field_54155 = class_10185.field_54098;
                     }

                     return "已停止小号 " + altName + " 的 Baritone 任务";
                  } else if (!ok[0]) {
                     session.setViewDistance(2);
                     return "Baritone 未识别任务: " + command;
                  } else {
                     bot.aiOwner = aiOwner;
                     bot.controlling = true;
                     bot.idleTicks = 0;
                     if (player != null) {
                        player.field_3913.field_54155 = class_10185.field_54098;
                     }

                     return "已向小号 " + altName + " 发送 Baritone 任务: " + command;
                  }
               }
            }
         } else {
            return "小号 " + altName + " 当前不在线或尚未进服";
         }
      }
   }

   public static String describe(String altName) {
      AltBaritoneManager.Bot bot = BOTS.get(key(altName));
      return bot == null ? "小号 " + altName + " 没有 Baritone 任务" : "小号 " + altName + " Baritone: " + (bot.controlling ? "任务进行中" : "空闲");
   }

   public static void tickStart(class_310 client) {
      if (AltBaritoneManager.Api.present && !BOTS.isEmpty() && client != null) {
         tickCounter++;

         for (AltBaritoneManager.Bot bot : BOTS.values()) {
            AltSession session = bot.session == null ? null : AltManager.getSession(bot.session.getName());
            if (session == null || session != bot.session) {
               bot.close();
               BOTS.remove(bot.key, bot);
            } else if (bot.aiOwner != null && (!session.canUseAiControls() || bot.world != session.getWorld())) {
               stopAiTask(bot, session);
            } else {
               if (session.isReady() && bot.controlling) {
                  runWithAlt(client, session, () -> {
                     if (bot.world != session.getWorld()) {
                        bot.initWorld(session);
                     }

                     if (bot.worldReady) {
                        bot.fireTick(true, tickCounter);
                        bot.preTickFired = true;
                        boolean autoJump = (Boolean)client.field_1690.method_42423().method_41753();

                        try {
                           bot.firePlayerUpdate(true);
                        } finally {
                           client.field_1690.method_42423().method_41748(autoJump);
                        }

                        class_746 player = session.getPlayer();
                        if (player != null) {
                           bot.lookYaw = player.method_36454();
                           bot.lookPitch = player.method_36455();
                        }

                        class_636 manager = session.getInteractionManager();
                        if (manager != null) {
                           manager.method_2927();
                        }

                        if (bot.controlling) {
                           if (bot.hasActiveTask()) {
                              bot.idleTicks = 0;
                           } else if (++bot.idleTicks >= 10) {
                              releaseTask(bot, session);
                           }
                        }
                     }
                  });
               }
            }
         }
      }
   }

   public static void tickEnd(class_310 client) {
      if (AltBaritoneManager.Api.present && !BOTS.isEmpty() && client != null) {
         for (AltBaritoneManager.Bot bot : BOTS.values()) {
            AltSession session = bot.session == null ? null : AltManager.getSession(bot.session.getName());
            if (session == null || session != bot.session || !session.isReady()) {
               bot.preTickFired = false;
            } else if (bot.preTickFired) {
               runWithAlt(client, session, () -> {
                  try {
                     bot.firePlayerUpdate(false);
                     bot.fireTick(false, tickCounter);
                     if (bot.controlling) {
                        class_746 player = session.getPlayer();
                        if (player != null) {
                           player.method_36456(bot.lookYaw);
                           player.method_36457(bot.lookPitch);
                        }
                     }
                  } finally {
                     bot.preTickFired = false;
                  }
               });
            }
         }
      }
   }

   private static void releaseTask(AltBaritoneManager.Bot bot, AltSession session) {
      boolean aiTask = bot.aiOwner != null;
      bot.controlling = false;
      bot.aiOwner = null;
      bot.idleTicks = 0;
      if (!aiTask || session.canUseAiControls()) {
         session.stopSprinting();
      }
      if (aiTask) {
         session.releaseAiBaritoneInput();
      }
      session.setViewDistance(2);
      class_746 player = session.getPlayer();
      if (player != null && (!aiTask || !(player.field_3913 instanceof class_743))) {
         player.field_3913 = new class_743(class_310.method_1551().field_1690);
         player.field_3913.field_54155 = class_10185.field_54098;
      }

      System.out.println("[Sptest-Baritone] " + session.getName() + " Baritone 已释放控制");
   }

   private static void runWithAlt(class_310 client, AltSession session, Runnable action) {
      class_746 oldPlayer = client.field_1724;
      class_638 oldWorld = client.field_1687;
      class_636 oldInteraction = client.field_1761;

      try {
         client.field_1724 = session.getPlayer();
         client.field_1761 = session.getInteractionManager();
         ((MinecraftClientAccessor)client).setWorldDirect(session.getWorld());
         action.run();
      } catch (Throwable var10) {
         System.err.println("[Sptest-Baritone] " + session.getName() + " 后台任务异常: " + var10);
      } finally {
         client.field_1724 = oldPlayer;
         client.field_1761 = oldInteraction;
         ((MinecraftClientAccessor)client).setWorldDirect(oldWorld);
      }
   }

   private static boolean isStopCommand(String command) {
      String lower = command.toLowerCase(Locale.ROOT);
      return lower.startsWith("stop") || lower.startsWith("cancel");
   }

   private static String normalizeCommand(String raw) {
      String command = raw == null ? "" : raw.trim();

      while (command.startsWith("#") || command.startsWith("/")) {
         command = command.substring(1).trim();
      }

      return command;
   }

   private static String key(String name) {
      return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
   }

   private static final class Api {
      private static boolean present;
      private static Object PRE;
      private static Object POST;
      private static Object IN;
      private static Constructor<?> TICK_CTOR;
      private static Constructor<?> PLAYER_UPDATE_CTOR;
      private static Constructor<?> WORLD_CTOR;
      private static Constructor<?> IMPL_CTOR;
      private static Method ON_TICK;
      private static Method ON_POST_TICK;
      private static Method ON_PLAYER_UPDATE;
      private static Method ON_WORLD_EVENT;
      private static Method CMD_GET;
      private static Method CMD_EXECUTE;
      private static Method GET_BUS;
      private static Method GET_CMD;
      private static Method GET_WORLD_PROVIDER;
      private static Method GET_CURRENT_WORLD;
      private static Method GET_CONTEXT;
      private static Method GET_PATHING_CONTROL;
      private static Method GET_PATHING_BEHAVIOR;
      private static Method MOST_RECENT_IN_CONTROL;
      private static Method IS_PATHING;
      private static Object PRIMARY;

      private static void initialize() {
         try {
            if (!FabricLoader.getInstance().isModLoaded("baritone")) {
               return;
            }

            Class<?> apiClass = Class.forName("baritone.api.BaritoneAPI");
            Class<?> stateClass = Class.forName("baritone.api.event.events.type.EventState");
            PRE = enumValue(stateClass, "PRE");
            POST = enumValue(stateClass, "POST");
            Class<?> tickTypeClass = Class.forName("baritone.api.event.events.TickEvent$Type");
            IN = enumValue(tickTypeClass, "IN");
            Class<?> tickEventClass = Class.forName("baritone.api.event.events.TickEvent");
            TICK_CTOR = tickEventClass.getConstructor(stateClass, tickTypeClass, int.class);
            Class<?> playerUpdateClass = Class.forName("baritone.api.event.events.PlayerUpdateEvent");
            PLAYER_UPDATE_CTOR = playerUpdateClass.getConstructor(stateClass);
            Class<?> worldEventClass = Class.forName("baritone.api.event.events.WorldEvent");
            WORLD_CTOR = worldEventClass.getConstructor(class_638.class, stateClass);
            Class<?> busClass = Class.forName("baritone.api.event.listener.IEventBus");
            ON_TICK = busClass.getMethod("onTick", tickEventClass);
            ON_POST_TICK = busClass.getMethod("onPostTick", tickEventClass);
            ON_PLAYER_UPDATE = busClass.getMethod("onPlayerUpdate", playerUpdateClass);
            ON_WORLD_EVENT = busClass.getMethod("onWorldEvent", worldEventClass);
            Class<?> commandClass = Class.forName("baritone.api.command.manager.ICommandManager");
            CMD_GET = commandClass.getMethod("getCommand", String.class);
            CMD_EXECUTE = commandClass.getMethod("execute", String.class);
            Class<?> baritoneClass = Class.forName("baritone.api.IBaritone");
            GET_BUS = baritoneClass.getMethod("getGameEventHandler");
            GET_CMD = baritoneClass.getMethod("getCommandManager");
            GET_WORLD_PROVIDER = baritoneClass.getMethod("getWorldProvider");
            Class<?> worldProviderClass = Class.forName("baritone.api.cache.IWorldProvider");
            GET_CURRENT_WORLD = worldProviderClass.getMethod("getCurrentWorld");
            GET_CONTEXT = baritoneClass.getMethod("getPlayerContext");
            Class<?> controlManagerClass = Class.forName("baritone.api.pathing.calc.IPathingControlManager");
            GET_PATHING_CONTROL = baritoneClass.getMethod("getPathingControlManager");
            MOST_RECENT_IN_CONTROL = controlManagerClass.getMethod("mostRecentInControl");
            Class<?> pathingBehaviorClass = Class.forName("baritone.api.behavior.IPathingBehavior");
            GET_PATHING_BEHAVIOR = baritoneClass.getMethod("getPathingBehavior");
            IS_PATHING = pathingBehaviorClass.getMethod("isPathing");
            Object provider = apiClass.getMethod("getProvider").invoke(null);
            Class<?> providerClass = Class.forName("baritone.api.IBaritoneProvider");
            Object primary = providerClass.getMethod("getPrimaryBaritone").invoke(provider);
            if (primary == null) {
               return;
            }

            PRIMARY = primary;
            IMPL_CTOR = primary.getClass().getDeclaredConstructor(class_310.class);
            IMPL_CTOR.setAccessible(true);
            present = true;
            System.out.println("[Sptest-Baritone] 已检测到 Baritone，可给小号分配独立任务");
         } catch (Throwable var15) {
            System.err.println("[Sptest-Baritone] 初始化失败（将禁用该功能）: " + var15);
         }
      }

      private static Object enumValue(Class<?> type, String name) {
         return Enum.valueOf((Class) type, name);
      }

      private static Object createBot() {
         if (present && IMPL_CTOR != null) {
            try {
               return IMPL_CTOR.newInstance(class_310.method_1551());
            } catch (Throwable var1) {
               System.err.println("[Sptest-Baritone] 创建实例失败: " + var1);
               return null;
            }
         } else {
            return null;
         }
      }

      static {
         initialize();
      }
   }

   private static final class Bot {
      private final String key;
      private final Object baritone;
      private final Object context;
      private final Object bus;
      private final Object commandManager;
      private volatile class_638 world;
      private volatile AltSession session;
      private volatile boolean worldReady;
      private volatile boolean controlling;
      private Object aiOwner;
      private volatile boolean preTickFired;
      private int idleTicks;
      private float lookYaw;
      private float lookPitch;

      private Bot(String key, Object baritone) throws ReflectiveOperationException {
         this.key = key;
         this.baritone = baritone;
         this.context = AltBaritoneManager.Api.GET_CONTEXT.invoke(baritone);
         this.bus = AltBaritoneManager.Api.GET_BUS.invoke(baritone);
         this.commandManager = AltBaritoneManager.Api.GET_CMD.invoke(baritone);
      }

      private void fireTick(boolean pre, int count) {
         try {
            Object event = AltBaritoneManager.Api.TICK_CTOR
               .newInstance(pre ? AltBaritoneManager.Api.PRE : AltBaritoneManager.Api.POST, AltBaritoneManager.Api.IN, count);
            (pre ? AltBaritoneManager.Api.ON_TICK : AltBaritoneManager.Api.ON_POST_TICK).invoke(this.bus, event);
         } catch (Throwable var4) {
            throw new RuntimeException(var4);
         }
      }

      private void firePlayerUpdate(boolean pre) {
         try {
            Object event = AltBaritoneManager.Api.PLAYER_UPDATE_CTOR.newInstance(pre ? AltBaritoneManager.Api.PRE : AltBaritoneManager.Api.POST);
            AltBaritoneManager.Api.ON_PLAYER_UPDATE.invoke(this.bus, event);
         } catch (Throwable var3) {
            throw new RuntimeException(var3);
         }
      }

      private void initWorld(AltSession session) {
         this.session = session;
         this.world = session.getWorld();
         this.worldReady = false;
         this.preTickFired = false;

         try {
            Object event = AltBaritoneManager.Api.WORLD_CTOR.newInstance(this.world, AltBaritoneManager.Api.POST);
            AltBaritoneManager.Api.ON_WORLD_EVENT.invoke(this.bus, event);
            this.worldReady = true;
            System.out.println("[Sptest-Baritone] " + session.getName() + " 世界已初始化");
         } catch (Throwable var5) {
            try {
               Object provider = AltBaritoneManager.Api.GET_WORLD_PROVIDER.invoke(this.baritone);
               AltBaritoneManager.Api.GET_CURRENT_WORLD.invoke(provider);
               this.worldReady = true;
               System.out.println("[Sptest-Baritone] " + session.getName() + " 世界已初始化（兜底）");
            } catch (Throwable var4) {
               var5.addSuppressed(var4);
               System.err.println("[Sptest-Baritone] " + session.getName() + " 初始化世界失败: " + var5);
            }
         }
      }

      private boolean executeCommand(String command) throws ReflectiveOperationException {
         return AltBaritoneManager.Api.CMD_EXECUTE.invoke(this.commandManager, command) instanceof Boolean value && value;
      }

      private boolean hasActiveTask() {
         try {
            Object controlManager = AltBaritoneManager.Api.GET_PATHING_CONTROL.invoke(this.baritone);
            if (AltBaritoneManager.Api.MOST_RECENT_IN_CONTROL.invoke(controlManager) instanceof Optional<?> optional && optional.isPresent()) {
               return true;
            } else {
               Object pathingBehavior = AltBaritoneManager.Api.GET_PATHING_BEHAVIOR.invoke(this.baritone);
               return Boolean.TRUE.equals(AltBaritoneManager.Api.IS_PATHING.invoke(pathingBehavior));
            }
         } catch (Throwable var4) {
            return true;
         }
      }

      private void close() {
         try {
            Object event = AltBaritoneManager.Api.WORLD_CTOR.newInstance(null, AltBaritoneManager.Api.POST);
            AltBaritoneManager.Api.ON_WORLD_EVENT.invoke(this.bus, event);
         } catch (Throwable var2) {
         }

         this.worldReady = false;
         this.preTickFired = false;
      }
   }
}
