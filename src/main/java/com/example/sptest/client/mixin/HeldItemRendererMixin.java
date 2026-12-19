package com.example.sptest.client.mixin;

import com.example.sptest.client.view.ViewManager;
import net.minecraft.class_11659;
import net.minecraft.class_4587;
import net.minecraft.class_746;
import net.minecraft.class_759;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({class_759.class})
public abstract class HeldItemRendererMixin {
   @Inject(
      method = {"method_22976(FLnet/minecraft/class_4587;Lnet/minecraft/class_11659;Lnet/minecraft/class_746;I)V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$hideFirstPersonHand(float tickDelta, class_4587 matrices, class_11659 queue, class_746 player, int light, CallbackInfo ci) {
      if (ViewManager.isOverridden()) {
         ci.cancel();
      }
   }
}
