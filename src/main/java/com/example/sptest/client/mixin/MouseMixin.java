package com.example.sptest.client.mixin;

import com.example.sptest.client.view.ViewManager;
import net.minecraft.class_310;
import net.minecraft.class_312;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({class_312.class})
public abstract class MouseMixin {
   @Shadow
   private double field_1789;
   @Shadow
   private double field_1787;

   @Inject(
      method = {"method_1606"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$customLook(double timeDelta, CallbackInfo ci) {
      class_310 client = class_310.method_1551();
      if (ViewManager.isOverridden() && client.field_1755 == null) {
         ViewManager.onMouseDelta(this.field_1789, this.field_1787);
         this.field_1789 = 0.0;
         this.field_1787 = 0.0;
         ci.cancel();
      }
   }
}
