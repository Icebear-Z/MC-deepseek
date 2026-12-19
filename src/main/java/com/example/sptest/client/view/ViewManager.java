package com.example.sptest.client.view;

import com.example.sptest.client.ai.AiRouter;
import com.example.sptest.client.alt.AltManager;
import com.example.sptest.client.alt.AltSession;
import java.util.UUID;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_3532;
import net.minecraft.class_742;

public final class ViewManager {
   private static ViewManager.Mode mode = ViewManager.Mode.SELF;
   private static UUID targetUuid;
   private static String targetName = "";
   private static float yaw;
   private static float pitch;
   private static double fallbackX;
   private static double fallbackY;
   private static double fallbackZ;
   private static int missingTicks;
   private static String notice = "";

   private ViewManager() {
   }

   public static boolean isOverridden() {
      return mode != ViewManager.Mode.SELF;
   }

   public static ViewManager.Mode getMode() {
      return mode;
   }

   public static String getTargetName() {
      return targetName;
   }

   public static boolean isTarget(UUID uuid) {
      return mode == ViewManager.Mode.PLAYER && targetUuid != null && targetUuid.equals(uuid);
   }

   public static String getNotice() {
      return notice;
   }

   public static float getYaw() {
      return yaw;
   }

   public static float getPitch() {
      return pitch;
   }

   public static void setSelf() {
      setSelf("");
   }

   public static void setSelf(String message) {
      mode = ViewManager.Mode.SELF;
      targetUuid = null;
      targetName = "";
      missingTicks = 0;
      notice = message == null ? "" : message;
   }

   public static boolean setTargetByName(String name) {
      if (name != null && !name.isBlank()) {
         class_310 client = class_310.method_1551();
         if (client.method_1548() != null && name.equalsIgnoreCase(client.method_1548().method_1676())) {
            setSelf();
            return true;
         } else if ("self".equalsIgnoreCase(name)) {
            setSelf();
            return true;
         } else if (client.field_1687 == null) {
            return false;
         } else {
            for (class_742 player : client.field_1687.method_18456()) {
               String playerName = player.method_7334().name();
               if (playerName != null && playerName.equalsIgnoreCase(name)) {
                  setTarget(player);
                  return true;
               }
            }

            AltSession session = AltManager.getSession(name);
            if (session != null && session.getState() == AltSession.State.PLAYING) {
               mode = ViewManager.Mode.PLAYER;
               targetUuid = null;
               targetName = session.getName();
               AiRouter.detach(session);
               class_243 pos = session.getPredictedPos();
               if (pos != null) {
                  fallbackX = pos.field_1352;
                  fallbackY = pos.field_1351 + 1.62;
                  fallbackZ = pos.field_1350;
               }

               missingTicks = 0;
               notice = "";
               return true;
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   public static void setTarget(class_742 player) {
      class_310 client = class_310.method_1551();
      if (client.field_1724 == player) {
         setSelf();
      } else {
         if (client.field_1761 != null) {
            try {
               client.field_1761.method_2925();
            } catch (Throwable var3) {
            }
         }

         mode = ViewManager.Mode.PLAYER;
         targetUuid = player.method_5667();
         targetName = player.method_7334().name();
         AltSession session = AltManager.getSession(targetName);
         if (session != null) AiRouter.detach(session);
         yaw = player.method_36454();
         pitch = player.method_36455();
         missingTicks = 0;
         notice = "";
      }
   }

   public static void reset() {
      setSelf();
      fallbackZ = 0.0;
      fallbackY = 0.0;
      fallbackX = 0.0;
      yaw = 0.0F;
      pitch = 0.0F;
   }

   public static void onMouseDelta(double rawDx, double rawDy) {
      class_310 client = class_310.method_1551();
      double sensitivity = (Double)client.field_1690.method_42495().method_41753();
      double f = sensitivity * 0.6 + 0.2;
      double g = f * f * f * 8.0;
      double dx = rawDx * g;
      double dy = rawDy * g;
      if ((Boolean)client.field_1690.method_72706().method_41753()) {
         dx = -dx;
      }

      if ((Boolean)client.field_1690.method_42438().method_41753()) {
         dy = -dy;
      }

      yaw += (float)(dx * 0.15);
      pitch += (float)(dy * 0.15);
      pitch = class_3532.method_15363(pitch, -90.0F, 90.0F);
   }

   public static void tick(class_310 client) {
      if (mode != ViewManager.Mode.SELF) {
         if (client.field_1687 == null) {
            setSelf("已退出当前世界，视角自动恢复");
         } else {
            if (AltManager.isAlt(targetName)) {
               AltSession session = AltManager.getSession(targetName);
               if (session != null && !session.isAlive()) {
                  setSelf("小号已断开，视角已恢复");
                  return;
               }
            }

            class_742 target = findTarget(client);
            if (target == null) {
               missingTicks++;
               class_243 altPos = getAltPredictedPos(client);
               if (altPos != null) {
                  fallbackX = altPos.field_1352;
                  fallbackY = altPos.field_1351 + 1.62;
                  fallbackZ = altPos.field_1350;
                  AltSession session = getAltSession();
                  if (session != null) {
                     session.controlTick(client, yaw, pitch);
                  }
               } else {
                  if (missingTicks > 40) {
                     setSelf("视角目标已离开视野");
                  }
               }
            } else {
               missingTicks = 0;
               AltSession session = getAltSession();
               if (session != null) {
                  session.controlTick(client, yaw, pitch);
               }
            }
         }
      }
   }

   private static class_742 findTarget(class_310 client) {
      if (client.field_1687 != null && targetUuid != null) {
         for (class_742 player : client.field_1687.method_18456()) {
            if (player.method_5667().equals(targetUuid)) {
               return player;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private static AltSession getAltSession() {
      if (targetName == null || targetName.isBlank()) {
         return null;
      } else if (!AltManager.isAlt(targetName)) {
         return null;
      } else {
         AltSession session = AltManager.getSession(targetName);
         return session != null && session.getState() == AltSession.State.PLAYING ? session : null;
      }
   }

   private static class_243 getAltPredictedPos(class_310 client) {
      AltSession session = getAltSession();
      return session != null ? session.getPredictedPos() : null;
   }

   public static class_243 getCameraPos(float tickDelta) {
      class_310 client = class_310.method_1551();
      if (mode == ViewManager.Mode.PLAYER) {
         class_742 target = findTarget(client);
         if (target != null) {
            class_243 base = target.method_30950(tickDelta);
            return base.method_1031(0.0, target.method_18381(target.method_18376()), 0.0);
         } else {
            AltSession session = getAltSession();
            class_243 predicted = session != null ? session.getPredictedPos() : null;
            return predicted != null ? predicted.method_1031(0.0, 1.62, 0.0) : new class_243(fallbackX, fallbackY, fallbackZ);
         }
      } else {
         return null;
      }
   }

   public static String getModeLabel() {
      return switch (mode) {
         case SELF -> "自己";
         case PLAYER -> targetName != null && !targetName.isBlank() ? targetName : "玩家";
      };
   }

   public static String getOverlayText() {
      if (mode == ViewManager.Mode.PLAYER) {
         AltSession session = getAltSession();
         return session != null
            ? "视角: " + targetName + " [小号]  HP " + (int)session.getHealth() + " 饥饿 " + session.getFood() + " | WASD/空格 控制 | /sptest view self 返回"
            : "视角: " + targetName + " [仅观察] | /sptest view self 返回";
      } else {
         return "";
      }
   }

   public static enum Mode {
      SELF,
      PLAYER;
   }
}
