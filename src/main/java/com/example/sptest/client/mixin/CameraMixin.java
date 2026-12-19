package com.example.sptest.client.mixin;

import com.example.sptest.client.view.ViewManager;
import net.minecraft.class_1297;
import net.minecraft.class_1937;
import net.minecraft.class_243;
import net.minecraft.class_4184;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({class_4184.class})
public abstract class CameraMixin {
   @Inject(
      method = {"method_19321(Lnet/minecraft/class_1937;Lnet/minecraft/class_1297;ZZF)V"},
      at = {@At("RETURN")},
      require = 0
   )
   private void sptest$applyCustomCamera(class_1937 area, class_1297 focusedEntity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
      if (ViewManager.isOverridden()) {
         class_243 pos = ViewManager.getCameraPos(tickDelta);
         if (pos != null) {
            ((CameraAccessor)this).sptest$setPos(pos);
         }

         ((CameraAccessor)this).sptest$setRotation(ViewManager.getYaw(), ViewManager.getPitch());
      }
   }
}
