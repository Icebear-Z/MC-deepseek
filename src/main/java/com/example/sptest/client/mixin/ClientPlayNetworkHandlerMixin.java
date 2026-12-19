package com.example.sptest.client.mixin;

import com.example.sptest.client.world.WorldSwitchManager;
import net.minecraft.class_11173;
import net.minecraft.class_2535;
import net.minecraft.class_2678;
import net.minecraft.class_2708;
import net.minecraft.class_2724;
import net.minecraft.class_2749;
import net.minecraft.class_2799;
import net.minecraft.class_310;
import net.minecraft.class_5892;
import net.minecraft.class_634;
import net.minecraft.class_746;
import net.minecraft.class_2799.class_2800;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {class_634.class},
   priority = 1000
)
public class ClientPlayNetworkHandlerMixin {
   @Inject(
      method = {"method_11120"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_310;method_1481(Lnet/minecraft/class_638;)V",
         shift = Shift.AFTER
      )},
      require = 0
   )
   private void sptest$onGameJoinAfterJoinWorld(class_2678 packet, CallbackInfo ci) {
      if (WorldSwitchManager.isInSinglePlayer() || WorldSwitchManager.isEnteringSinglePlayer()) {
         System.out.println("[Sptest-Mixin] ✅ onGameJoin(AFTER joinWorld): 清空 client.player 以创建新 player");
         class_310.method_1551().field_1724 = null;
         if (WorldSwitchManager.isRemoteWorld() && WorldSwitchManager.isEnteringSinglePlayer()) {
            System.out.println("[Sptest-Mixin] ✅ enterRemoteWorld 完成：inSinglePlayer=true");
            WorldSwitchManager.markEnterRemoteComplete();
         }
      }
   }

   @Inject(
      method = {"method_47658"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void onUnloadWorld(CallbackInfo ci) {
      if ((WorldSwitchManager.isEnteringSinglePlayer() || WorldSwitchManager.isInSinglePlayer()) && (Object) this == WorldSwitchManager.getServerNetworkHandler()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_54134"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void onClearWorld(CallbackInfo ci) {
      if ((WorldSwitchManager.isEnteringSinglePlayer() || WorldSwitchManager.isInSinglePlayer()) && (Object) this == WorldSwitchManager.getServerNetworkHandler()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_11122"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$onHealthUpdate(class_2749 packet, CallbackInfo ci) {
      if (WorldSwitchManager.isInSinglePlayer()) {
         if ((Object) this == WorldSwitchManager.getServerNetworkHandler()) {
            class_746 sp = WorldSwitchManager.getServerPlayer();
            if (sp != null) {
               try {
                  sp.method_3138(packet.method_11833());
                  sp.method_7344().method_7580(packet.method_11831());
                  sp.method_7344().method_7581(packet.method_11834());
               } catch (Throwable var5) {
               }

               ci.cancel();
            }
         }
      }
   }

   @Inject(
      method = {"method_11157"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$onPlayerPositionLook(class_2708 packet, CallbackInfo ci) {
      if (WorldSwitchManager.isInSinglePlayer() || WorldSwitchManager.isEnteringSinglePlayer()) {
         if ((Object) this == WorldSwitchManager.getServerNetworkHandler()) {
            if (WorldSwitchManager.getServerPlayer() != null) {
               WorldSwitchManager.applyServerPositionLook(packet);
               ci.cancel();
            }
         }
      }
   }

   @Inject(
      method = {"method_70581"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$onWaypoint(class_11173 packet, CallbackInfo ci) {
      if (WorldSwitchManager.isInSinglePlayer() || WorldSwitchManager.isEnteringSinglePlayer()) {
         if ((Object) this == WorldSwitchManager.getServerNetworkHandler()) {
            ci.cancel();
         }
      }
   }

   @Inject(
      method = {"method_34075"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$onDeathMessage(class_5892 packet, CallbackInfo ci) {
      if (WorldSwitchManager.isInSinglePlayer()) {
         if ((Object) this == WorldSwitchManager.getServerNetworkHandler()) {
            System.out.println("[Sptest-Mixin] 服务器端玩家死亡，自动重生");
            class_2535 conn = WorldSwitchManager.getServerConnection();
            if (conn != null) {
               try {
                  conn.method_10743(new class_2799(class_2800.field_12774));
               } catch (Throwable var5) {
                  System.err.println("[Sptest] 发送 respawn 包失败: " + var5.getMessage());
               }
            }

            ci.cancel();
         }
      }
   }

   @Inject(
      method = {"method_11117"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$onPlayerRespawn(class_2724 packet, CallbackInfo ci) {
      if (WorldSwitchManager.isInSinglePlayer()) {
         if ((Object) this == WorldSwitchManager.getServerNetworkHandler()) {
            System.out.println("[Sptest-Mixin] 服务器端玩家重生包被忽略（不影响单人测试存档）");
            ci.cancel();
         }
      }
   }
}
