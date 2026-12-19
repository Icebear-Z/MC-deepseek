package com.example.sptest.client.world;

import com.example.sptest.client.alt.AltManager;
import com.example.sptest.client.antiafk.AntiAfkManager;
import com.example.sptest.client.mixin.MinecraftClientAccessor;
import com.example.sptest.client.view.ViewManager;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import net.minecraft.class_10182;
import net.minecraft.class_1132;
import net.minecraft.class_1267;
import net.minecraft.class_1928;
import net.minecraft.class_1934;
import net.minecraft.class_1940;
import net.minecraft.class_1959;
import net.minecraft.class_2169;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_238;
import net.minecraft.class_2535;
import net.minecraft.class_2561;
import net.minecraft.class_2708;
import net.minecraft.class_2793;
import net.minecraft.class_2794;
import net.minecraft.class_2828;
import net.minecraft.class_2874;
import net.minecraft.class_2897;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3229;
import net.minecraft.class_3232;
import net.minecraft.class_3532;
import net.minecraft.class_3754;
import net.minecraft.class_412;
import net.minecraft.class_442;
import net.minecraft.class_4766;
import net.minecraft.class_5284;
import net.minecraft.class_5285;
import net.minecraft.class_5321;
import net.minecraft.class_5363;
import net.minecraft.class_634;
import net.minecraft.class_636;
import net.minecraft.class_638;
import net.minecraft.class_639;
import net.minecraft.class_642;
import net.minecraft.class_6796;
import net.minecraft.class_6880;
import net.minecraft.class_7059;
import net.minecraft.class_7134;
import net.minecraft.class_7196;
import net.minecraft.class_746;
import net.minecraft.class_7699;
import net.minecraft.class_7701;
import net.minecraft.class_7712;
import net.minecraft.class_7723;
import net.minecraft.class_7871;
import net.minecraft.class_7923;
import net.minecraft.class_7924;
import net.minecraft.class_8197;
import net.minecraft.class_8198;
import net.minecraft.class_2828.class_2830;
import net.minecraft.class_2828.class_2831;
import net.minecraft.class_2828.class_5911;
import net.minecraft.class_642.class_8678;
import net.minecraft.class_6880.class_6883;
import net.minecraft.class_7225.class_7226;
import net.minecraft.class_7225.class_7874;

public class WorldSwitchManager {
   private static class_638 serverWorld;
   private static class_746 serverPlayer;
   private static class_634 serverNetworkHandler;
   private static class_2535 serverConnection;
   private static class_636 serverInteractionManager;
   private static double serverVelY;
   private static boolean serverOnGround = true;
   private static boolean serverPosInitialized;
   private static long serverTeleportSeq;
   private static long lastServerTeleportSeq;
   private static long lastServerMoveMs;
   private static double serverSentX;
   private static double serverSentY;
   private static double serverSentZ;
   private static float serverSentYaw;
   private static float serverSentPitch;
   private static boolean serverSentOnGround;
   private static boolean serverSentOnce;
   private static volatile boolean inSinglePlayer = false;
   private static volatile boolean enteringSinglePlayer = false;
   private static volatile boolean returningToServer = false;
   private static volatile boolean isRemoteWorld = false;
   private static WorldSaveManager.SaveEntry currentEntry;

   public static boolean isInSinglePlayer() {
      return inSinglePlayer;
   }

   public static boolean isEnteringSinglePlayer() {
      return enteringSinglePlayer;
   }

   public static boolean isReturningToServer() {
      return returningToServer;
   }

   public static boolean isRemoteWorld() {
      return isRemoteWorld;
   }

   public static void markEnterRemoteComplete() {
      enteringSinglePlayer = false;
      inSinglePlayer = true;
   }

   public static class_638 getServerWorld() {
      return serverWorld;
   }

   public static class_2535 getServerConnection() {
      return serverConnection;
   }

   public static class_634 getServerNetworkHandler() {
      return serverNetworkHandler;
   }

   public static class_746 getServerPlayer() {
      return serverPlayer;
   }

   public static void enterSinglePlayer(WorldSaveManager.SaveEntry entry) {
      if (!inSinglePlayer && !enteringSinglePlayer && entry != null) {
         class_310 client = class_310.method_1551();
         if (client != null) {
            client.execute(() -> doEnter(client, entry));
         }
      }
   }

   public static void enterRemoteWorld(String address) {
      if (!inSinglePlayer && !enteringSinglePlayer) {
         class_310 client = class_310.method_1551();
         if (client != null) {
            client.execute(() -> doEnterRemote(client, address));
         }
      }
   }

   public static void returnToServer(boolean save) {
      if (inSinglePlayer) {
         class_310 client = class_310.method_1551();
         if (client != null) {
            ViewManager.reset();
            client.execute(() -> doReturn(client, save));
         }
      }
   }

   public static void fullQuitToTitle() {
      class_310 client = class_310.method_1551();
      if (client != null) {
         client.execute(() -> {
            System.out.println("[Sptest] ───────── 完全退出到标题屏幕 ─────────");

            try {
               AltManager.disconnectAll();
            } catch (Throwable var13) {
            }

            try {
               ViewManager.reset();
            } catch (Throwable var12) {
            }

            inSinglePlayer = false;
            enteringSinglePlayer = false;
            returningToServer = false;
            boolean wasRemote = isRemoteWorld;
            isRemoteWorld = false;
            if (!wasRemote) {
               try {
                  class_1132 server = client.method_1576();
                  if (server != null) {
                     try {
                        server.method_3747(false);
                     } catch (Throwable var10) {
                        try {
                           server.close();
                        } catch (Throwable var9) {
                        }
                     }
                  }
               } catch (Throwable var11) {
                  System.err.println("[Sptest] 关闭IntegratedServer出错: " + var11.getMessage());
               }

               try {
                  class_2535 localConn = ((MinecraftClientAccessor)client).getIntegratedServerConnection();
                  if (localConn != null) {
                     localConn.method_10747(class_2561.method_43470("Quit to title"));
                  }
               } catch (Throwable var8) {
                  System.err.println("[Sptest] 关闭本地连接出错: " + var8.getMessage());
               }

               try {
                  ((MinecraftClientAccessor)client).setServerField(null);
                  ((MinecraftClientAccessor)client).setIntegratedServerConnection(null);
                  ((MinecraftClientAccessor)client).setIntegratedServerRunning(false);
               } catch (Throwable var7) {
               }
            } else {
               try {
                  class_634 curHandler = client.method_1562();
                  if (curHandler != null) {
                     class_2535 curConn = curHandler.method_48296();
                     if (curConn != null) {
                        curConn.method_10747(class_2561.method_43470("Quit to title"));
                     }
                  }
               } catch (Throwable var6) {
                  System.err.println("[Sptest] 断开远程服务器连接出错: " + var6.getMessage());
               }
            }

            try {
               if (serverConnection != null) {
                  serverConnection.method_10747(class_2561.method_43470("Quit to title"));
               }
            } catch (Throwable var5) {
               System.err.println("[Sptest] 关闭服务器连接出错: " + var5.getMessage());
            }

            AntiAfkManager.setEnabled(false);
            serverWorld = null;
            serverPlayer = null;
            serverNetworkHandler = null;
            serverConnection = null;
            serverInteractionManager = null;
            currentEntry = null;
            client.method_72099();
            client.method_1507(new class_442());
            System.out.println("[Sptest] ───────── 已退出到标题屏幕 ─────────");
         });
      }
   }

   public static void tickServerConnection() {
      try {
         if (serverNetworkHandler != null) {
            serverNetworkHandler.method_18784();
         }
      } catch (Throwable var4) {
         System.err.println("[Sptest] serverHandler.tick 异常: " + var4.getMessage());
      }

      try {
         if (serverConnection != null) {
            serverConnection.method_10754();
         }
      } catch (Throwable var3) {
         System.err.println("[Sptest] serverConn.tick 异常: " + var3.getMessage());
      }

      try {
         if (serverWorld != null) {
            serverWorld.method_38534();
         }
      } catch (Throwable var2) {
         System.err.println("[Sptest] serverWorld 区块更新异常: " + var2.getMessage());
      }

      try {
         tickServerMovement();
      } catch (Throwable var1) {
         System.err.println("[Sptest] 后台服务器玩家移动异常: " + var1.getMessage());
      }
   }

   private static void tickServerMovement() {
      if (!isReturningToServer()) {
         class_638 world = serverWorld;
         class_746 player = serverPlayer;
         class_2535 conn = serverConnection;
         if (world != null && player != null && conn != null && conn.method_10758()) {
            class_310 client = class_310.method_1551();
            if (client == null || client.field_1724 != player && client.field_1687 != world) {
               if (!serverPosInitialized) {
                  serverOnGround = player.method_24828();
                  serverVelY = 0.0;
                  serverPosInitialized = true;
               }

               if (serverTeleportSeq != lastServerTeleportSeq) {
                  lastServerTeleportSeq = serverTeleportSeq;
                  serverVelY = 0.0;
                  serverOnGround = true;
                  serverSentOnce = false;
               }

               boolean stationary = player.method_31549().field_7479 || player.method_5765() || player.method_6128();
               if (!stationary) {
                  double x = player.method_23317();
                  double y = player.method_23318();
                  double z = player.method_23321();
                  int chunkX = class_3532.method_15357(x) >> 4;
                  int chunkZ = class_3532.method_15357(z) >> 4;
                  if (!world.method_2935().method_12123(chunkX, chunkZ)) {
                     return;
                  }

                  serverVelY = (serverVelY - 0.08) * 0.98;
                  if (serverVelY < -3.0) {
                     serverVelY = -3.0;
                  }

                  boolean hitVertical = false;
                  double dy = serverVelY;
                  int steps = Math.max(1, (int)Math.ceil(Math.abs(dy) / 0.05));
                  double stepY = dy / steps;
                  double nextY = y;

                  for (int i = 0; i < steps; i++) {
                     if (!canStand(world, x, nextY + stepY, z)) {
                        hitVertical = true;
                        break;
                     }

                     nextY += stepY;
                  }

                  if (hitVertical) {
                     if (serverVelY < 0.0) {
                        serverOnGround = true;
                     }

                     serverVelY = 0.0;
                  } else {
                     serverOnGround = false;
                  }

                  player.method_5814(x, nextY, z);
                  player.method_24830(serverOnGround);
               }

               sendServerMovement(player, conn);
            }
         }
      }
   }

   private static boolean canStand(class_638 world, double x, double y, double z) {
      class_238 box = new class_238(x - 0.3, y + 0.001, z - 0.3, x + 0.3, y + 1.799, z + 0.3);
      return world.method_18026(box);
   }

   private static void sendServerMovement(class_746 player, class_2535 conn) {
      float yaw = player.method_36454();
      float pitch = player.method_36455();
      boolean moved = !serverSentOnce
         || Math.abs(player.method_23317() - serverSentX) > 1.0E-4
         || Math.abs(player.method_23318() - serverSentY) > 1.0E-4
         || Math.abs(player.method_23321() - serverSentZ) > 1.0E-4;
      boolean looked = yaw != serverSentYaw || pitch != serverSentPitch;
      boolean groundChanged = serverOnGround != serverSentOnGround;
      class_2828 packet = null;
      if (!serverSentOnce || moved) {
         packet = new class_2830(player.method_23317(), player.method_23318(), player.method_23321(), yaw, pitch, serverOnGround, false);
      } else if (looked) {
         packet = new class_2831(yaw, pitch, serverOnGround, false);
      } else if (groundChanged) {
         packet = new class_5911(serverOnGround, false);
      } else {
         long now = System.currentTimeMillis();
         if (now - lastServerMoveMs < 500L) {
            return;
         }

         packet = new class_2830(player.method_23317(), player.method_23318(), player.method_23321(), yaw, pitch, serverOnGround, false);
      }

      try {
         conn.method_10743(packet);
         lastServerMoveMs = System.currentTimeMillis();
         serverSentOnce = true;
         serverSentX = player.method_23317();
         serverSentY = player.method_23318();
         serverSentZ = player.method_23321();
         serverSentYaw = yaw;
         serverSentPitch = pitch;
         serverSentOnGround = serverOnGround;
      } catch (Throwable var10) {
         System.err.println("[Sptest] 后台服务器玩家发包失败: " + var10.getMessage());
      }
   }

   public static void applyServerPositionLook(class_2708 packet) {
      class_746 player = serverPlayer;
      if (player != null && packet != null) {
         try {
            class_10182 next = class_10182.method_63639(class_10182.method_63638(player), packet.comp_3228(), packet.comp_3229());
            player.method_33574(next.comp_3148());
            player.method_18799(next.comp_3149());
            player.method_36456(next.comp_3150());
            player.method_36457(next.comp_3151());
            player.method_24830(true);
            serverVelY = 0.0;
            serverOnGround = true;
            serverPosInitialized = true;
            serverSentOnce = false;
            serverTeleportSeq++;
            class_2535 conn = serverConnection;
            if (conn != null && conn.method_10758()) {
               conn.method_10743(new class_2793(packet.comp_3133()));
            }
         } catch (Throwable var4) {
            System.err.println("[Sptest] 应用服务器传送失败: " + var4.getMessage());
         }
      }
   }

   private static String connStatus() {
      return serverConnection == null ? "[null]" : "[isOpen=" + serverConnection.method_10758() + ", channel=" + (getChannelOpen() ? "OPEN" : "CLOSED") + "]";
   }

   private static boolean getChannelOpen() {
      try {
         Field f = class_2535.class.getDeclaredField("channel");
         f.setAccessible(true);
         Object ch = f.get(serverConnection);
         if (ch == null) {
            return false;
         } else {
            Method m = ch.getClass().getMethod("isOpen");
            return (Boolean)m.invoke(ch);
         }
      } catch (Throwable var3) {
         return false;
      }
   }

   private static void doEnter(class_310 client, WorldSaveManager.SaveEntry entry) {
      try {
         ViewManager.reset();
         if (client.field_1687 == null || client.field_1724 == null || client.method_1542()) {
            System.err.println("[Sptest] ❌ 进入失败：当前不在服务器中");
            return;
         }

         class_634 handler = client.method_1562();
         if (handler == null) {
            System.err.println("[Sptest] ❌ 进入失败：getNetworkHandler() == null");
            return;
         }

         serverWorld = client.field_1687;
         serverPlayer = client.field_1724;
         serverNetworkHandler = handler;
         serverConnection = handler.method_48296();
         serverInteractionManager = client.field_1761;
         currentEntry = entry;
         System.out.println("[Sptest] ───────── 进入单人世界开始 ─────────");
         System.out.println("[Sptest] [0/6] 保存状态完成, conn=" + connStatus());
         enteringSinglePlayer = true;
         AntiAfkManager.setEnabled(entry.antiAfk);
         System.out.println("[Sptest] [1/4] 开始 createFlatWorld, conn=" + connStatus());
         createFlatWorld(client, entry);
         class_1132 is = client.method_1576();
         if (is != null) {
            try {
               is.method_74061(false);
               System.out.println("[Sptest] 已禁用自动保存");
            } catch (Throwable var5) {
               System.err.println("[Sptest] 禁用自动保存失败: " + var5.getMessage());
            }
         }

         System.out.println("[Sptest] [2/4] createFlatWorld 返回, conn=" + connStatus());
         enteringSinglePlayer = false;
         inSinglePlayer = true;
         System.out.println("[Sptest] [3/4] 单人世界启动完成, conn=" + connStatus());
         System.out.println("[Sptest] [4/4] 等待 onGameJoin 创建新 player...");
         System.out.println("[Sptest] ───────── 进入单人世界结束 ─────────");
      } catch (Throwable var6) {
         System.err.println("[Sptest] ❌ 进入单人世界异常: " + var6.getMessage());
         var6.printStackTrace();
         rollbackEnter();
      }
   }

   private static void doEnterRemote(class_310 client, String address) {
      try {
         ViewManager.reset();
         if (client.field_1687 == null || client.field_1724 == null) {
            System.err.println("[Sptest] ❌ 进入远程世界失败：当前不在服务器中");
            return;
         }

         class_634 handler = client.method_1562();
         if (handler == null) {
            System.err.println("[Sptest] ❌ 进入远程世界失败：getNetworkHandler() == null");
            return;
         }

         String host = address;
         int port = 25565;
         int colon = address.lastIndexOf(58);
         if (colon > 0 && colon < address.length() - 1) {
            try {
               host = address.substring(0, colon);
               port = Integer.parseInt(address.substring(colon + 1));
            } catch (NumberFormatException var8) {
            }
         }

         serverWorld = client.field_1687;
         serverPlayer = client.field_1724;
         serverNetworkHandler = handler;
         serverConnection = handler.method_48296();
         serverInteractionManager = client.field_1761;
         currentEntry = null;
         System.out.println("[Sptest] ───────── 进入远程世界开始: " + host + ":" + port + " ─────────");
         System.out.println("[Sptest] [0/3] 保存状态完成, conn=" + connStatus());
         enteringSinglePlayer = true;
         isRemoteWorld = true;
         class_642 info = new class_642(address, host, class_8678.field_45611);
         System.out.println("[Sptest] [1/3] 开始 ConnectScreen.connect");
         class_639 serverAddr = new class_639(host, port);
         class_412.method_36877(null, client, serverAddr, info, false, null);
         System.out.println("[Sptest] [2/3] ConnectScreen.connect 已启动，等待 onGameJoin...");
      } catch (Throwable var9) {
         System.err.println("[Sptest] ❌ 进入远程世界异常: " + var9.getMessage());
         var9.printStackTrace();
         rollbackEnter();
      }
   }

   private static void rollbackEnter() {
      System.out.println("[Sptest] ⚠️  回滚 Enter 状态");
      enteringSinglePlayer = false;
      inSinglePlayer = false;
      isRemoteWorld = false;
      AntiAfkManager.setEnabled(false);

      try {
         class_310 client = class_310.method_1551();
         if (client != null) {
            try {
               class_1132 s = client.method_1576();
               if (s != null) {
                  try {
                     s.method_3747(false);
                  } catch (Throwable var9) {
                     try {
                        s.close();
                     } catch (Throwable var8) {
                     }
                  }
               }
            } catch (Throwable var10) {
            }

            try {
               ((MinecraftClientAccessor)client).setServerField(null);
            } catch (Throwable var7) {
            }

            try {
               ((MinecraftClientAccessor)client).setIntegratedServerConnection(null);
            } catch (Throwable var6) {
            }

            try {
               ((MinecraftClientAccessor)client).setIntegratedServerRunning(false);
            } catch (Throwable var5) {
            }

            if (client.field_1724 == null && serverPlayer != null) {
               client.field_1724 = serverPlayer;
            }

            try {
               client.method_1507(null);
            } catch (Throwable var4) {
            }
         }
      } catch (Throwable var11) {
      }

      serverWorld = null;
      serverPlayer = null;
      serverNetworkHandler = null;
      serverConnection = null;
      serverInteractionManager = null;
      currentEntry = null;
   }

   private static void doReturn(class_310 client, boolean save) {
      returningToServer = true;
      System.out.println("[Sptest] ───────── 返回服务器开始, save=" + save + ", conn=" + connStatus());
      class_638 sWorld = serverWorld;
      class_746 sPlayer = serverPlayer;
      class_634 sHandler = serverNetworkHandler;
      class_636 sInteraction = serverInteractionManager;
      WorldSaveManager.SaveEntry sEntry = currentEntry;
      class_634 staleHandler = client.method_1562();

      try {
         try {
            client.method_1507(null);
         } catch (Throwable var54) {
         }

         if (isRemoteWorld) {
            try {
               class_634 curHandler = client.method_1562();
               if (curHandler != null && curHandler != sHandler) {
                  class_2535 curConn = curHandler.method_48296();
                  if (curConn != null) {
                     curConn.method_10747(class_2561.method_43470("Returning to original server"));
                  }
               }
            } catch (Throwable var53) {
               System.err.println("[Sptest] 断开远程服务器连接出错: " + var53.getMessage());
            }
         } else {
            class_1132 is = client.method_1576();
            if (is != null) {
               if (save) {
                  try {
                     is.method_3723(true, true, false);
                     System.out.println("[Sptest] 已保存单人世界");
                  } catch (Throwable var52) {
                     System.err.println("[Sptest] save 出错: " + var52.getMessage());
                  }
               }

               try {
                  is.method_3747(false);
               } catch (Throwable var51) {
                  System.err.println("[Sptest] server.stop 出错: " + var51.getMessage());

                  try {
                     is.close();
                  } catch (Throwable var50) {
                  }
               }

               try {
                  int waitTicks;
                  for (waitTicks = 0; is.method_3806() && waitTicks < 100; waitTicks++) {
                     Thread.sleep(50L);
                  }

                  System.out.println("[Sptest] 服务器停止完成, 等待了 " + waitTicks + " ticks");
               } catch (Throwable var55) {
                  System.err.println("[Sptest] 等待服务器停止出错: " + var55.getMessage());
               }
            }

            try {
               class_2535 localConn = ((MinecraftClientAccessor)client).getIntegratedServerConnection();
               if (localConn != null) {
                  localConn.method_10747(class_2561.method_43470("Returning to server"));
               }
            } catch (Throwable var49) {
               System.err.println("[Sptest] 关闭本地连接出错: " + var49.getMessage());
            }

            try {
               ((MinecraftClientAccessor)client).setServerField(null);
               ((MinecraftClientAccessor)client).setIntegratedServerConnection(null);
               ((MinecraftClientAccessor)client).setIntegratedServerRunning(false);
            } catch (Throwable var48) {
            }
         }

         System.out.println("[Sptest] 远程世界/单人测试世界清理完毕, conn=" + connStatus());
         inSinglePlayer = false;
         enteringSinglePlayer = false;
         isRemoteWorld = false;
         if (sWorld != null) {
            try {
               ((MinecraftClientAccessor)client).setWorldDirect(sWorld);
            } catch (Throwable var47) {
               System.err.println("[Sptest] Accessor setWorld失败: " + var47.getMessage());

               try {
                  client.field_1687 = sWorld;
               } catch (Throwable var46) {
               }
            }

            try {
               client.field_1769.method_3244(sWorld);
            } catch (Throwable var45) {
            }

            try {
               client.field_1713.method_3045(sWorld);
            } catch (Throwable var44) {
            }

            try {
               client.field_1773.method_71112(sWorld);
            } catch (Throwable var43) {
            }

            try {
               client.method_24288();
            } catch (Throwable var42) {
            }

            System.out.println("[Sptest] ✅ serverWorld 已恢复");
         }

         if (sPlayer != null) {
            try {
               client.field_1724 = sPlayer;
            } catch (Throwable var41) {
               System.err.println("[Sptest] 恢复 player 失败: " + var41.getMessage());
            }
         }

         if (sInteraction != null) {
            try {
               client.field_1761 = sInteraction;
            } catch (Throwable var40) {
               System.err.println("[Sptest] 恢复 interactionManager 失败: " + var40.getMessage());
            }
         }

         if (sPlayer != null) {
            try {
               client.method_1504(sPlayer);
            } catch (Throwable var39) {
               System.err.println("[Sptest] setCameraEntity失败: " + var39.getMessage());
            }
         }

         if (sWorld != null && sPlayer != null) {
            try {
               XaeroWorldMapCompat.onFakeWorldReturn(staleHandler, sHandler);
            } catch (Throwable var38) {
               System.err.println("[Sptest] 重置 Xaero 世界地图会话失败: " + var38.getMessage());
            }
         }

         if (!save && sEntry != null && !sEntry.isOriginal) {
            try {
               WorldSaveManager.delete(sEntry.id);
               System.out.println("[Sptest] 不保存返回：已删除存档 " + sEntry.id);
            } catch (Throwable var37) {
               System.err.println("[Sptest] 删除存档出错: " + var37.getMessage());
            }
         }

         try {
            client.method_1507(null);
         } catch (Throwable var36) {
         }

         try {
            client.field_1729.method_1612();
         } catch (Throwable var35) {
         }

         System.out.println("[Sptest] ───────── 返回服务器结束 ─────────");
      } catch (Throwable var56) {
         System.err.println("[Sptest] ❌ 返回服务器异常: " + var56.getMessage());
         var56.printStackTrace();
      } finally {
         returningToServer = false;
         inSinglePlayer = false;
         enteringSinglePlayer = false;
         isRemoteWorld = false;
         ViewManager.reset();
         AntiAfkManager.setEnabled(false);
         serverWorld = null;
         serverPlayer = null;
         serverNetworkHandler = null;
         serverConnection = null;
         serverInteractionManager = null;
         currentEntry = null;
      }
   }

   private static void createFlatWorld(class_310 client, WorldSaveManager.SaveEntry entry) {
      class_7196 loader = client.method_41735();
      File worldDir = WorldSaveManager.getWorldDir(entry.id);
      File levelDat = new File(worldDir, "level.dat");
      if (levelDat.exists()) {
         System.out.println("[Sptest] 检测到已有存档，使用 start() 加载: " + entry.id + (entry.isOriginal ? " (原版)" : ""));
         loader.method_57784(entry.id, () -> {
            System.err.println("[Sptest] 加载存档被取消");
            rollbackEnter();
         });
      } else if (entry.isOriginal) {
         System.err.println("[Sptest] ❌ 原版存档缺少 level.dat，无法加载: " + entry.id);
         rollbackEnter();
      } else {
         System.out.println("[Sptest] 创建新存档: " + entry.id);

         class_1928 gameRules;
         try {
            gameRules = new class_1928(class_7712.field_40260.comp_1011());
         } catch (Throwable var13) {
            try {
               Field f = class_7701.class.getDeclaredField("DEFAULT_ENABLED_FEATURES");
               f.setAccessible(true);
               gameRules = new class_1928((class_7699)f.get(null));
            } catch (Throwable var12) {
               throw new RuntimeException("无法创建 GameRules", var12);
            }
         }

         class_1940 levelInfo = new class_1940(entry.name, class_1934.field_9220, false, class_1267.field_5801, true, gameRules, class_7712.field_40260);
         long seed = parseSeed(entry.seed);
         boolean isFlat = "flat".equalsIgnoreCase(entry.worldType);
         class_5285 generatorOptions = new class_5285(seed, false, false);
         Function<class_7874, class_7723> dimensionsSupplier = registries -> {
            class_7871<class_1959> biomeLookup = registries.method_46762(class_7924.field_41236);
            class_7871<class_7059> structureSetLookup = registries.method_46762(class_7924.field_41248);
            class_7871<class_6796> featureLookup = registries.method_46762(class_7924.field_41245);
            class_7226<class_2874> dimTypeLookup = registries.method_46762(class_7924.field_41241);
            class_7871<class_5284> chunkSettingsLookup = registries.method_46762(class_7924.field_41243);
            class_7871<class_8197> multiNoisePresetLookup = registries.method_46762(class_7924.field_43089);
            class_2794 overworldGenerator;
            if (isFlat) {
               class_3232 flatConfig = class_3232.method_14309(biomeLookup, structureSetLookup, featureLookup);
               flatConfig.method_14327().clear();

               for (String layerId : entry.flatLayers != null && !entry.flatLayers.isEmpty()
                  ? entry.flatLayers
                  : Collections.singletonList("minecraft:smooth_stone")) {
                  if (layerId != null && !layerId.isEmpty()) {
                     class_2248 b = getBlockById(layerId);
                     if (b != null) {
                        flatConfig.method_14327().add(new class_3229(1, b));
                     }
                  }
               }

               if (flatConfig.method_14327().isEmpty()) {
                  flatConfig.method_14327().add(new class_3229(1, class_2246.field_10360));
               }

               flatConfig.method_14330();
               overworldGenerator = new class_2897(flatConfig);
            } else {
               class_6880<class_5284> overworldSettings = chunkSettingsLookup.method_46747(class_5284.field_26355);
               class_6883<class_8197> overworldPreset = multiNoisePresetLookup.method_46747(class_8198.field_42992);
               overworldGenerator = new class_3754(class_4766.method_49503(overworldPreset), overworldSettings);
            }

            class_6880<class_2874> netherDimType = dimTypeLookup.method_46747(class_7134.field_37667);
            class_6880<class_5284> netherSettings = chunkSettingsLookup.method_46747(class_5284.field_26357);
            class_6883<class_8197> netherPreset = multiNoisePresetLookup.method_46747(class_8198.field_42991);
            class_3754 netherGenerator = new class_3754(class_4766.method_49503(netherPreset), netherSettings);
            class_6880<class_2874> endDimType = dimTypeLookup.method_46747(class_7134.field_37668);
            class_6880<class_5284> endSettings = chunkSettingsLookup.method_46747(class_5284.field_26358);
            class_3754 endGenerator = new class_3754(class_2169.method_46680(biomeLookup), endSettings);
            Map<class_5321<class_5363>, class_5363> map = new HashMap<>();
            map.put(class_5363.field_25412, new class_5363(dimTypeLookup.method_46747(class_7134.field_37666), overworldGenerator));
            map.put(class_5363.field_25413, new class_5363(netherDimType, netherGenerator));
            map.put(class_5363.field_25414, new class_5363(endDimType, endGenerator));
            return new class_7723(map);
         };
         loader.method_41895(entry.id, levelInfo, generatorOptions, dimensionsSupplier, null);
      }
   }

   private static long parseSeed(String seedStr) {
      if (seedStr != null && !seedStr.trim().isEmpty()) {
         String s = seedStr.trim();

         try {
            return Long.parseLong(s);
         } catch (NumberFormatException var3) {
            return s.hashCode();
         }
      } else {
         return new Random().nextLong();
      }
   }

   private static class_2248 getBlockById(String blockId) {
      if (blockId == null) {
         return class_2246.field_10360;
      } else {
         String bid = blockId.trim();
         if (bid.isEmpty()) {
            return class_2246.field_10360;
         } else {
            if (!bid.contains(":")) {
               bid = "minecraft:" + bid;
            }

            try {
               class_2960 id = class_2960.method_60655(bid.split(":", 2)[0], bid.split(":", 2)[1]);
               class_2248 b = (class_2248)class_7923.field_41175.method_63535(id);
               if (b != null && b != class_2246.field_10124) {
                  return b;
               }
            } catch (Throwable var4) {
            }

            return class_2246.field_10360;
         }
      }
   }

   private static void deleteWorldDir(String id) {
      try {
         File dir = WorldSaveManager.getWorldDir(id);
         if (dir.exists()) {
            deleteRecursive(dir);
         }
      } catch (Exception var2) {
         System.err.println("[Sptest] 删除存档目录失败: " + var2.getMessage());
      }
   }

   private static void deleteRecursive(File f) {
      if (f.isDirectory()) {
         File[] children = f.listFiles();
         if (children != null) {
            for (File c : children) {
               deleteRecursive(c);
            }
         }
      }

      f.delete();
   }
}
