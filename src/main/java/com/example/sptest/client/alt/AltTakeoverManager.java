package com.example.sptest.client.alt;

import com.example.sptest.client.mixin.ClientWorldMapAccessor;
import com.example.sptest.client.mixin.MinecraftClientAccessor;
import com.example.sptest.client.view.ViewManager;
import com.example.sptest.client.world.WorldSwitchManager;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Optional;
import net.minecraft.class_1268;
import net.minecraft.class_2535;
import net.minecraft.class_2561;
import net.minecraft.class_2886;
import net.minecraft.class_310;
import net.minecraft.class_320;
import net.minecraft.class_634;
import net.minecraft.class_636;
import net.minecraft.class_638;
import net.minecraft.class_7202;
import net.minecraft.class_743;
import net.minecraft.class_746;
import net.minecraft.class_7472;
import net.minecraft.class_2828.class_2830;

public final class AltTakeoverManager {
   private static boolean active;
   private static String activeAlt;
   private static class_320 originalSession;
   private static class_636 mainInteraction;
   private static class_634 mainHandler;
   private static class_2535 parkedMainConnection;
   private static String lastMessage = "";
   private static long lastParkedMoveMs;
   private static final File AUTOLOGIN_FILE = new File("sptest_autologin.txt");
   private static String autoLoginCommand = loadAutoLoginCommand();

   private AltTakeoverManager() {
   }

   public static boolean isActive() {
      return active;
   }

   public static boolean isActiveAlt(String name) {
      return active && name != null && name.equalsIgnoreCase(activeAlt);
   }

   public static String getActiveAlt() {
      return activeAlt;
   }

   public static class_634 getMainHandler() {
      return parkedMainConnection == null ? mainHandler : ParkedConnectionHandler.getParkedHandler(parkedMainConnection);
   }

   public static String getMainName() {
      return originalSession == null ? null : originalSession.method_1676();
   }

   public static String getLastMessage() {
      return lastMessage;
   }

   public static boolean isMainParkedRecoverable() {
      return parkedMainConnection != null
         && parkedMainConnection.method_10758()
         && ParkedConnectionHandler.isParked(parkedMainConnection)
         && ParkedConnectionHandler.getFailure(parkedMainConnection) == null;
   }

   public static String getAutoLoginCommand() {
      return autoLoginCommand;
   }

   public static boolean setAutoLoginCommand(String command) {
      String trimmed = command == null ? "" : command.trim();
      if (trimmed.equalsIgnoreCase("off") || trimmed.equalsIgnoreCase("clear")) {
         trimmed = "";
      }

      autoLoginCommand = trimmed;

      try {
         if (trimmed.isEmpty()) {
            if (AUTOLOGIN_FILE.exists()) {
               AUTOLOGIN_FILE.delete();
            }
         } else {
            Files.writeString(AUTOLOGIN_FILE.toPath(), trimmed, StandardCharsets.UTF_8);
         }

         return true;
      } catch (Exception var3) {
         System.err.println("[Sptest-Alt] 保存自动登录指令失败: " + var3.getMessage());
         return false;
      }
   }

   private static String loadAutoLoginCommand() {
      try {
         return !AUTOLOGIN_FILE.exists() ? "" : Files.readString(AUTOLOGIN_FILE.toPath(), StandardCharsets.UTF_8).trim();
      } catch (Exception var1) {
         return "";
      }
   }

   public static boolean takeOver(String name) {
      lastMessage = "";
      if (name != null && !name.isBlank()) {
         class_310 client = class_310.method_1551();
         if (client.field_1687 == null || client.field_1724 == null || client.method_1562() == null) {
            lastMessage = "当前不在服务器世界中";
            return false;
         } else if (WorldSwitchManager.isInSinglePlayer() || WorldSwitchManager.isEnteringSinglePlayer()) {
            lastMessage = "请先回到主服务器世界，再接管小号";
            return false;
         } else if (active) {
            return switchForegroundAlt(name);
         } else {
            AltSession alt = AltManager.getSession(name);
            if (alt != null && alt.isReady()) {
               class_634 handler = client.method_1562();
               class_2535 mainConn = handler.method_48296();
               if (mainConn.method_10758() && alt.getConnection().method_10758() && mainConn != alt.getConnection()) {
                  class_320 oldSession = client.method_1548();
                  class_638 oldWorld = client.field_1687;
                  class_746 oldPlayer = client.field_1724;
                  class_636 oldInteraction = client.field_1761;

                  try {
                     ParkedConnectionHandler.park(mainConn, handler, oldInteraction);
                     class_320 altSession = new class_320(alt.getName(), alt.getOfflineUuid(), "", Optional.empty(), Optional.empty());
                     swapForeground(client, alt.getWorld(), alt.getPlayer(), alt.getInteractionManager(), altSession);
                     alt.setForeground(true);
                     ViewManager.setSelf();
                     alt.activateBossBars();
                     originalSession = oldSession;
                     mainInteraction = oldInteraction;
                     mainHandler = handler;
                     parkedMainConnection = mainConn;
                     active = true;
                     activeAlt = alt.getName();
                     AltBaritoneManager.stopPrimaryTask();
                     lastMessage = "已接管小号 " + activeAlt + "，主号保持在线";
                     System.out
                        .println(
                           "[Sptest-Alt] switched to "
                              + activeAlt
                              + " mainConnection="
                              + System.identityHashCode(mainConn)
                              + " altConnection="
                              + System.identityHashCode(alt.getConnection())
                        );
                     notifyChat(lastMessage);
                     return true;
                  } catch (Throwable var12) {
                     try {
                        alt.setForeground(false);
                        swapForeground(client, oldWorld, oldPlayer, oldInteraction, oldSession);
                        ParkedConnectionHandler.unpark(mainConn, handler);
                     } catch (Throwable var11) {
                        var12.addSuppressed(var11);
                     }

                     lastMessage = "切入失败: " + var12.getMessage();
                     System.err.println("[Sptest-Alt] " + lastMessage);
                     return false;
                  }
               } else {
                  lastMessage = "连接已中断或目标不是独立连接，无法接管";
                  return false;
               }
            } else {
               lastMessage = alt != null && alt.getContextFailure() != null ? alt.getContextFailure() : "小号世界尚未就绪，请先连接小号并等待加载完成";
               return false;
            }
         }
      } else {
         lastMessage = "小号名字为空";
         return false;
      }
   }

   private static boolean switchForegroundAlt(String name) {
      if (isActiveAlt(name)) {
         lastMessage = "已经在接管小号 " + activeAlt;
         return false;
      } else {
         AltSession next = AltManager.getSession(name);
         if (next != null && next.isReady()) {
            AltSession current = AltManager.getSession(activeAlt);
            if (current == null) {
               lastMessage = "当前接管的小号状态异常，请先返回主玩家";
               return false;
            } else {
               class_310 client = class_310.method_1551();
               class_320 nextSession = new class_320(next.getName(), next.getOfflineUuid(), "", Optional.empty(), Optional.empty());

               try {
                  current.setForeground(false);
                  swapForeground(client, next.getWorld(), next.getPlayer(), next.getInteractionManager(), nextSession);
                  next.setForeground(true);
                  ViewManager.setSelf();
                  next.activateBossBars();
                  activeAlt = next.getName();
                  AltBaritoneManager.stopPrimaryTask();
                  lastMessage = "已切换接管小号 " + activeAlt + "，主号仍在后台";
                  System.out
                     .println(
                        "[Sptest-Alt] switched takeover to "
                           + activeAlt
                           + " mainConnection="
                           + System.identityHashCode(parkedMainConnection)
                           + " altConnection="
                           + System.identityHashCode(next.getConnection())
                     );
                  notifyChat(lastMessage);
                  return true;
               } catch (Throwable var8) {
                  try {
                     class_320 currentSession = new class_320(current.getName(), current.getOfflineUuid(), "", Optional.empty(), Optional.empty());
                     swapForeground(client, current.getWorld(), current.getPlayer(), current.getInteractionManager(), currentSession);
                     current.setForeground(true);
                     current.activateBossBars();
                  } catch (Throwable var7) {
                     var8.addSuppressed(var7);
                  }

                  lastMessage = "切换接管失败: " + var8.getMessage();
                  System.err.println("[Sptest-Alt] " + lastMessage);
                  return false;
               }
            }
         } else {
            lastMessage = next != null && next.getContextFailure() != null ? next.getContextFailure() : "小号世界尚未就绪，请先连接小号并等待加载完成";
            return false;
         }
      }
   }

   public static void refreshForegroundAlt(AltSession alt) {
      if (active && isActiveAlt(alt.getName()) && alt.isForeground()) {
         class_310 client = class_310.method_1551();
         if (client.method_1548().method_1676().equals(alt.getName())) {
            swapForeground(client, alt.getWorld(), alt.getPlayer(), alt.getInteractionManager(), client.method_1548());
            alt.activateBossBars();
         }
      }
   }

   public static boolean returnToMain() {
      lastMessage = "";
      if (!active) {
         lastMessage = "当前没有接管小号";
         return false;
      } else {
         AltSession alt = AltManager.getSession(activeAlt);
         boolean altDisconnected = alt != null && (alt.getState() == AltSession.State.FAILED || alt.getState() == AltSession.State.CLOSED);
         if (alt != null
            && (alt.isReady() || altDisconnected)
            && parkedMainConnection != null
            && parkedMainConnection.method_10758()
            && ParkedConnectionHandler.isReady(parkedMainConnection)) {
            class_310 client = class_310.method_1551();
            class_320 altSession = client.method_1548();
            class_638 altWorld = client.field_1687;
            class_746 altPlayer = client.field_1724;
            class_636 altInteraction = client.field_1761;

            try {
               class_634 restoredHandler = ParkedConnectionHandler.getParkedHandler(parkedMainConnection);
               class_636 restoredInteraction = ParkedConnectionHandler.getParkedInteractionManager(parkedMainConnection);
               alt.setForeground(false);
               AltBaritoneManager.stopPrimaryTask();
               swapForeground(
                  client,
                  ParkedConnectionHandler.getParkedWorld(parkedMainConnection),
                  ParkedConnectionHandler.getParkedPlayer(parkedMainConnection),
                  restoredInteraction,
                  originalSession
               );
               ParkedConnectionHandler.unpark(parkedMainConnection, restoredHandler);
               ViewManager.setSelf();
               System.out
                  .println(
                     "[Sptest-Alt] returned to mainConnection="
                        + System.identityHashCode(parkedMainConnection)
                        + " altConnection="
                        + System.identityHashCode(alt.getConnection())
                  );
               active = false;
               activeAlt = null;
               originalSession = null;
               mainInteraction = null;
               mainHandler = null;
               parkedMainConnection = null;
               lastMessage = "已返回主玩家，小号保持在线";
               notifyChat(lastMessage);
               return true;
            } catch (Throwable var10) {
               try {
                  swapForeground(client, altWorld, altPlayer, altInteraction, altSession);
                  alt.setForeground(true);
               } catch (Throwable var9) {
                  var10.addSuppressed(var9);
               }

               lastMessage = "切回失败: " + var10.getMessage();
               System.err.println("[Sptest-Alt] " + lastMessage);
               return false;
            }
         } else {
            lastMessage = alt != null && alt.getContextFailure() != null
               ? alt.getContextFailure()
               : (
                  parkedMainConnection != null && !ParkedConnectionHandler.isReady(parkedMainConnection)
                     ? "主号后台世界不完整: " + ParkedConnectionHandler.getFailure(parkedMainConnection)
                     : "主号或小号连接正在转服/已断开，无法切回"
               );
            return false;
         }
      }
   }

   private static class_634 parkedMainHandler() {
      return active && parkedMainConnection != null && parkedMainConnection.method_10758()
         ? ParkedConnectionHandler.getParkedHandler(parkedMainConnection)
         : null;
   }

   public static boolean sendMainCommand(String command) {
      class_634 handler = parkedMainHandler();
      if (handler != null && command != null) {
         String cmd = command.trim();
         if (cmd.startsWith("/")) {
            cmd = cmd.substring(1);
         }

         if (cmd.isEmpty()) {
            return false;
         } else {
            handler.method_52787(new class_7472(cmd));
            return true;
         }
      } else {
         return false;
      }
   }

   public static boolean sendMainChat(String message) {
      class_634 handler = parkedMainHandler();
      if (handler != null && message != null && !message.isEmpty()) {
         handler.method_45729(message);
         return true;
      } else {
         return false;
      }
   }

   public static boolean mainUseItem() {
      class_634 handler = parkedMainHandler();
      if (handler != null && parkedMainConnection != null) {
         class_638 world = ParkedConnectionHandler.getParkedWorld(parkedMainConnection);
         class_746 player = ParkedConnectionHandler.getParkedPlayer(parkedMainConnection);
         if (world != null && player != null) {
            class_7202 sequences = ((ClientWorldMapAccessor)world).sptest$getPendingUpdateManager().method_41937();

            try {
               handler.method_52787(new class_2886(class_1268.field_5808, sequences.method_41942(), player.method_36454(), player.method_36455()));
            } catch (Throwable var7) {
               if (sequences != null) {
                  try {
                     sequences.close();
                  } catch (Throwable var6) {
                     var7.addSuppressed(var6);
                  }
               }

               throw var7;
            }

            if (sequences != null) {
               sequences.close();
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean mainAttack() {
      class_634 handler = parkedMainHandler();
      if (handler != null && parkedMainConnection != null) {
         class_638 world = ParkedConnectionHandler.getParkedWorld(parkedMainConnection);
         class_746 player = ParkedConnectionHandler.getParkedPlayer(parkedMainConnection);
         return world != null && player != null ? CombatHelper.attack(player, world, AltSettings.AttackMode.NEAREST, handler::method_52787) : false;
      } else {
         return false;
      }
   }

   private static void swapForeground(class_310 client, class_638 world, class_746 player, class_636 interaction, class_320 session) {
      ((MinecraftClientSessionAccessor)client).sptest$setSession(session);
      if (player != null && (session == null || !AltBaritoneManager.isControlling(session.method_1676()))) {
         player.field_3913 = new class_743(client.field_1690);
      }

      client.field_1724 = player;
      client.field_1761 = interaction;
      ((MinecraftClientAccessor)client).setWorldDirect(world);
      ((MinecraftClientAccessor)client).sptest$setWorld(world);
      client.method_1504(player);
      client.method_1507(null);
      client.field_1729.method_1612();
   }

   public static void tick(class_310 client) {
      if (active) {
         if (ViewManager.isOverridden()) {
            ViewManager.setSelf();
         }

         if (parkedMainConnection != null && parkedMainConnection.method_10758()) {
            try {
               parkedMainConnection.method_10754();
               if (ParkedConnectionHandler.isReady(parkedMainConnection)) {
                  class_634 parkedHandler = ParkedConnectionHandler.getParkedHandler(parkedMainConnection);
                  if (parkedHandler != null) {
                     parkedHandler.method_18784();
                     sendParkedMovement(parkedHandler);
                  }
               }

               class_638 parkedWorld = ParkedConnectionHandler.getParkedWorld(parkedMainConnection);
               if (parkedWorld != null) {
                  parkedWorld.method_38534();
               }
            } catch (Throwable var2) {
               System.err.println("[Sptest-Alt] 主号后台连接异常: " + var2.getMessage());
            }
         }

         AltSession alt = AltManager.getSession(activeAlt);
         if (alt != null
            && (alt.getState() == AltSession.State.FAILED || alt.getState() == AltSession.State.CLOSED)
            && parkedMainConnection != null
            && ParkedConnectionHandler.isReady(parkedMainConnection)) {
            returnToMain();
         }
      }
   }

   private static void sendParkedMovement(class_634 handler) {
      long now = System.currentTimeMillis();
      if (now - lastParkedMoveMs >= 500L) {
         class_638 world = ParkedConnectionHandler.getParkedWorld(parkedMainConnection);
         class_746 player = ParkedConnectionHandler.getParkedPlayer(parkedMainConnection);
         if (world != null && player != null) {
            lastParkedMoveMs = now;
            handler.method_52787(
               new class_2830(
                  player.method_23317(),
                  player.method_23318(),
                  player.method_23321(),
                  player.method_36454(),
                  player.method_36455(),
                  player.method_24828(),
                  false
               )
            );
         }
      }
   }

   public static void reset() {
      class_310 client = class_310.method_1551();
      if (originalSession != null && client != null) {
         ((MinecraftClientSessionAccessor)client).sptest$setSession(originalSession);
      }

      try {
         if (parkedMainConnection != null) {
            ParkedConnectionHandler.detach(parkedMainConnection);
            if (parkedMainConnection.method_10758()) {
               parkedMainConnection.method_10747(class_2561.method_43470("已退出服务器"));
            }
         }
      } finally {
         originalSession = null;
         active = false;
         activeAlt = null;
         mainInteraction = null;
         mainHandler = null;
         parkedMainConnection = null;
      }
   }

   private static void notifyChat(String message) {
      try {
         class_310 client = class_310.method_1551();
         if (client == null) {
            return;
         }

         client.execute(() -> {
            try {
               client.field_1705.method_1743().method_1812(class_2561.method_43470("[小号接管] " + message));
            } catch (Throwable var3) {
            }
         });
      } catch (Throwable var2) {
      }
   }
}
