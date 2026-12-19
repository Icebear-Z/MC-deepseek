package com.example.sptest.client.mixin;

import com.example.sptest.client.view.ViewManager;
import net.minecraft.class_1297;
import net.minecraft.class_4604;
import net.minecraft.class_742;
import net.minecraft.class_898;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({class_898.class})
public abstract class EntityRenderManagerMixin {
   @Inject(
      method = {"method_3950"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$hideViewTarget(class_1297 entity, class_4604 frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
      if (entity instanceof class_742 player && ViewManager.isTarget(player.method_5667())) {
         cir.setReturnValue(false);
      }
   }
}
