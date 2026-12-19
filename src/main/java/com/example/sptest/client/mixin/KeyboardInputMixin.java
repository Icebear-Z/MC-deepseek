package com.example.sptest.client.mixin;

import com.example.sptest.client.view.ViewManager;
import net.minecraft.class_10185;
import net.minecraft.class_241;
import net.minecraft.class_743;
import net.minecraft.class_744;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({class_743.class})
public abstract class KeyboardInputMixin extends class_744 {
   @Inject(
      method = {"method_3129"},
      at = {@At("RETURN")},
      require = 0
   )
   private void sptest$suppressMainPlayerInput(CallbackInfo ci) {
      if (ViewManager.isOverridden()) {
         this.field_54155 = new class_10185(false, false, false, false, false, false, false);
         this.field_55868 = class_241.field_1340;
      }
   }
}
