package com.example.sptest.client.mixin;

import com.example.sptest.client.view.ViewManager;
import com.example.sptest.client.world.WorldSwitchManager;
import net.minecraft.class_310;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {class_310.class},
   priority = 1000
)
public class MinecraftClientMixin {
   private long lastServerTickMs = 0L;

   @Inject(
      method = {"method_29610"},
      at = {@At("HEAD")},
      require = 0,
      cancellable = false
   )
   private void sptest$onStartIntegratedServerHead(CallbackInfo ci) {
      if (WorldSwitchManager.isEnteringSinglePlayer()) {
         System.out.println("[Sptest-Mixin] ✅ startIntegratedServer() 开始，enteringSinglePlayer=true");
      }
   }

   @Redirect(
      method = {"method_29610"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_310;method_72100()V"
      ),
      require = 0
   )
   private void sptest$skipDisconnect(class_310 self) {
      if (!WorldSwitchManager.isEnteringSinglePlayer()) {
         self.method_72100();
      } else {
         System.out.println("[Sptest-Mixin] ✅ @Redirect 跳过 disconnectWithProgressScreen() 成功");
      }
   }

   @Inject(
      method = {"method_1523(Z)V"},
      at = {@At("RETURN")},
      require = 0
   )
   private void sptest$onRenderEnd(boolean tick, CallbackInfo ci) {
      if (WorldSwitchManager.isInSinglePlayer() || WorldSwitchManager.isEnteringSinglePlayer()) {
         long now = System.currentTimeMillis();
         if (now - this.lastServerTickMs >= 50L) {
            this.lastServerTickMs = now;
            WorldSwitchManager.tickServerConnection();
         }
      }
   }

   @Inject(
      method = {"method_72100()V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$skipDisconnectProgressScreen(CallbackInfo ci) {
      if (WorldSwitchManager.isEnteringSinglePlayer()) {
         System.out.println("[Sptest-Mixin] ✅ 跳过 disconnectWithProgressScreen()");
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_76797(Z)V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$skipDisconnectProgressScreenBool(boolean stopSounds, CallbackInfo ci) {
      if (WorldSwitchManager.isEnteringSinglePlayer()) {
         System.out.println("[Sptest-Mixin] ✅ 跳过 disconnectWithProgressScreen(boolean=" + stopSounds + ")");
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_1536"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$cancelAttack(CallbackInfoReturnable<Boolean> cir) {
      if (ViewManager.isOverridden()) {
         cir.setReturnValue(false);
      }
   }

   @Inject(
      method = {"method_1583"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$cancelItemUse(CallbackInfo ci) {
      if (ViewManager.isOverridden()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_1590"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$cancelBlockBreaking(boolean breaking, CallbackInfo ci) {
      if (ViewManager.isOverridden()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_1511"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$cancelItemPick(CallbackInfo ci) {
      if (ViewManager.isOverridden()) {
         ci.cancel();
      }
   }
}
