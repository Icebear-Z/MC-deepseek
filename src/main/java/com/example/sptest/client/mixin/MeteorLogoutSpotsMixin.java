package com.example.sptest.client.mixin;

import net.minecraft.class_310;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"meteordevelopment/meteorclient/systems/modules/render/LogoutSpots"}
)
public abstract class MeteorLogoutSpotsMixin {
   @Inject(
      method = {"onTick"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$guardNullHandler(CallbackInfo ci) {
      class_310 client = class_310.method_1551();
      if (client == null || client.method_1562() == null || client.field_1687 == null) {
         ci.cancel();
      }
   }
}
