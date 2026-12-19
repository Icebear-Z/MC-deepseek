package com.example.sptest.client.alt;

import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1311;
import net.minecraft.class_1569;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2596;
import net.minecraft.class_2824;
import net.minecraft.class_2885;
import net.minecraft.class_2886;
import net.minecraft.class_3532;
import net.minecraft.class_3959;
import net.minecraft.class_3965;
import net.minecraft.class_638;
import net.minecraft.class_746;
import net.minecraft.class_239.class_240;
import net.minecraft.class_2828.class_2831;
import net.minecraft.class_3959.class_242;
import net.minecraft.class_3959.class_3960;

public final class CombatHelper {
   public static final double RANGE = 3.0;

   private CombatHelper() {
   }

   public static boolean attack(class_746 player, class_638 world, AltSettings.AttackMode mode, Consumer<class_2596<?>> sender) {
      if (player != null && world != null && sender != null) {
         class_1309 target = null;
         boolean aimed = false;
         if (mode == AltSettings.AttackMode.CROSSHAIR) {
            target = findCrosshairTarget(player, world);
            aimed = target != null;
         }

         if (target == null) {
            target = findNearestTarget(player, world);
         }

         if (target == null) {
            return false;
         } else {
            if (!aimed) {
               aim(player, target, sender);
            }

            sender.accept(class_2824.method_34206(target, player.method_5715()));
            player.method_6104(class_1268.field_5808);
            return true;
         }
      } else {
         return false;
      }
   }

   public static boolean rightClick(class_746 player, class_638 world, int sequence, Consumer<class_2596<?>> sender) {
      if (player != null && world != null && sender != null) {
         class_1268 hand = class_1268.field_5808;
         class_243 eye = player.method_33571();
         class_243 look = player.method_5828(1.0F);
         class_243 blockEnd = eye.method_1019(look.method_1021(4.5));
         class_3965 blockHit = world.method_17742(new class_3959(eye, blockEnd, class_3960.field_17559, class_242.field_1348, player));
         class_1297 entityTarget = null;
         double entityDistance = Double.MAX_VALUE;
         class_243 entityEnd = eye.method_1019(look.method_1021(3.0));

         for (class_1297 entity : world.method_18112()) {
            if (entity != player && !entity.method_7325() && entity.method_5805()) {
               Optional<class_243> hit = entity.method_5829().method_1014(0.1).method_992(eye, entityEnd);
               if (!hit.isEmpty()) {
                  double distance = eye.method_1025(hit.get());
                  if (distance < entityDistance) {
                     entityDistance = distance;
                     entityTarget = entity;
                  }
               }
            }
         }

         double blockDistance = blockHit.method_17783() == class_240.field_1333 ? Double.MAX_VALUE : eye.method_1025(blockHit.method_17784());
         if (entityTarget != null && entityDistance <= blockDistance) {
            sender.accept(class_2824.method_34207(entityTarget, player.method_5715(), hand));
         } else if (blockHit.method_17783() != class_240.field_1333) {
            sender.accept(new class_2885(hand, blockHit, sequence));
         } else {
            sender.accept(new class_2886(hand, sequence, player.method_36454(), player.method_36455()));
         }

         player.method_6104(hand);
         return true;
      } else {
         return false;
      }
   }

   /**
    * 自动左键：不锁定、不转向、不找怪，就是一直左键。
    * 准星正对着谁就打谁（3 格内），否则空挥；跟真人按着左键的效果一样。
    */
   public static boolean leftClick(class_746 player, class_638 world, java.util.function.Consumer<class_2596<?>> sender) {
      if (player == null || world == null || sender == null) {
         return false;
      }
      class_1309 aimed = findCrosshairAny(player, world);
      if (aimed != null) {
         sender.accept(class_2824.method_34206(aimed, player.method_5715()));
      }
      // 不管有没有打到东西，都挥一下手（这就是"一直左键"）
      player.method_6104(class_1268.field_5808);
      return true;
   }

   /** 准星正前方 3 格射线命中的活体（不做任何搜索、不转向）。 */
   private static class_1309 findCrosshairAny(class_746 player, class_638 world) {
      class_243 start = player.method_33571();
      class_243 end = start.method_1019(player.method_5828(1.0F).method_1021(3.0));
      class_3965 blockHit = world.method_17742(new class_3959(start, end, class_3960.field_17558, class_242.field_1348, player));
      if (blockHit.method_17783() != class_240.field_1333) {
         end = blockHit.method_17784();
      }
      class_1309 best = null;
      double bestDistance = Double.MAX_VALUE;
      for (class_1297 entity : world.method_18112()) {
         if (!(entity instanceof class_1309 living) || living == player || !living.method_5805() || living.method_7325()) {
            continue;
         }
         java.util.Optional<class_243> hit = living.method_5829().method_1014(0.1).method_992(start, end);
         if (hit.isPresent()) {
            double d = start.method_1025(hit.get());
            if (d < bestDistance) {
               bestDistance = d;
               best = living;
            }
         }
      }
      return best;
   }
   /** 让玩家转向某个实体（AI 用）。 */
   public static void aimAt(class_746 player, class_1297 target, java.util.function.Consumer<class_2596<?>> sender) {
      if (player != null && target != null) {
         aim(player, (class_1309) target, sender);
      }
   }

   /** NPC / 实体右键：同时发 INTERACT 和 INTERACT_AT，兼容 Citizens 之类的插件 NPC。 */
   public static boolean useEntityAt(class_746 player, class_1297 target, java.util.function.Consumer<class_2596<?>> sender) {
      if (player == null || target == null || sender == null) {
         return false;
      }
      aim(player, (class_1309) target, sender);
      class_243 hit = target.method_5829().method_1005();
      sender.accept(class_2824.method_34208(target, player.method_5715(), class_1268.field_5808, hit));
      sender.accept(class_2824.method_34207(target, player.method_5715(), class_1268.field_5808));
      player.method_6104(class_1268.field_5808);
      return true;
   }

   /** 指定目标攻击（AI 用：知道 entityId 就直接打）。 */
   public static boolean attackSpecific(class_746 player, class_1309 target, java.util.function.Consumer<class_2596<?>> sender) {
      if (player == null || target == null || sender == null) {
         return false;
      }
      aim(player, target, sender);
      sender.accept(class_2824.method_34206(target, player.method_5715()));
      player.method_6104(class_1268.field_5808);
      return true;
   }

   public static class_1309 findNearestTarget(class_746 player, class_638 world) {
      class_1309 best = null;
      double bestDistance = Double.MAX_VALUE;
      class_243 eye = player.method_33571();

      for (class_1297 entity : world.method_18112()) {
         if (isAttackableMonster(entity, player)) {
            class_1309 living = (class_1309)entity;
            class_238 box = living.method_5829();
            double distance = box.method_49271(eye);
            if (!(distance > 9.0) && distance < bestDistance) {
               bestDistance = distance;
               best = living;
            }
         }
      }

      return best;
   }

   public static class_1309 findCrosshairTarget(class_746 player, class_638 world) {
      class_243 start = player.method_33571();
      class_243 end = start.method_1019(player.method_5828(1.0F).method_1021(3.0));
      class_3965 blockHit = world.method_17742(new class_3959(start, end, class_3960.field_17558, class_242.field_1348, player));
      if (blockHit.method_17783() != class_240.field_1333) {
         end = blockHit.method_17784();
      }

      class_1309 best = null;
      double bestDistance = Double.MAX_VALUE;

      for (class_1297 entity : world.method_18112()) {
         if (isAttackableMonster(entity, player)) {
            class_1309 living = (class_1309)entity;
            class_238 box = living.method_5829();
            if (!(box.method_49271(start) > 9.0)) {
               Optional<class_243> hit = box.method_1014(0.1).method_992(start, end);
               if (!hit.isEmpty()) {
                  double distance = start.method_1025(hit.get());
                  if (distance < bestDistance) {
                     bestDistance = distance;
                     best = living;
                  }
               }
            }
         }
      }

      return best;
   }

   public static String describeTargets(class_746 player, class_638 world) {
      if (player != null && world != null) {
         int entities = 0;
         int monsters = 0;
         double nearest = Double.MAX_VALUE;
         class_243 eye = player.method_33571();

         for (class_1297 entity : world.method_18112()) {
            entities++;
            if (isAttackableMonster(entity, player)) {
               monsters++;
               nearest = Math.min(nearest, Math.sqrt(entity.method_5829().method_49271(eye)));
            }
         }

         return "entities=" + entities + " monsters=" + monsters + " nearest=" + (nearest == Double.MAX_VALUE ? "-" : String.format("%.2f", nearest));
      } else {
         return "world/player=null";
      }
   }

   private static boolean isAttackableMonster(class_1297 entity, class_746 player) {
      if (!(entity instanceof class_1309 living)) {
         return false;
      } else {
         return living != player && living.method_5805() && !living.method_7325()
            ? entity instanceof class_1569 || entity.method_5864().method_5891() == class_1311.field_6302
            : false;
      }
   }

   private static void aim(class_746 player, class_1309 target, Consumer<class_2596<?>> sender) {
      class_243 eye = player.method_33571();
      class_243 center = target.method_5829().method_1005();
      double dx = center.field_1352 - eye.field_1352;
      double dy = center.field_1351 - eye.field_1351;
      double dz = center.field_1350 - eye.field_1350;
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      float yaw = (float)(class_3532.method_15349(dz, dx) * 180.0 / Math.PI) - 90.0F;
      float pitch = (float)(-(class_3532.method_15349(dy, horizontal) * 180.0 / Math.PI));
      player.method_36456(yaw);
      player.method_36457(pitch);
      sender.accept(new class_2831(yaw, pitch, player.method_24828(), false));
   }
}
