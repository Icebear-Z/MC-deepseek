package com.example.sptest.client.mixin;

import com.example.sptest.client.alt.AltBaritoneManager;
import com.example.sptest.client.alt.AltSession;
import net.minecraft.class_1937;
import net.minecraft.class_746;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"baritone/gf"}
)
public class BaritonePlayerContextMixin {
   @Inject(
      method = {"player"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 1
   )
   private void sptest$player(CallbackInfoReturnable<class_746> cir) {
      AltSession alt = AltBaritoneManager.altForContext(this);
      if (alt != null && alt.getPlayer() != null) {
         cir.setReturnValue(alt.getPlayer());
      }
   }

   @Inject(
      method = {"world"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 1
   )
   private void sptest$world(CallbackInfoReturnable<class_1937> cir) {
      AltSession alt = AltBaritoneManager.altForContext(this);
      if (alt != null && alt.getWorld() != null) {
         cir.setReturnValue(alt.getWorld());
      }
   }
}
