package com.example.sptest.client.mixin;

import com.mojang.datafixers.util.Either;
import java.util.Map;
import java.util.UUID;
import net.minecraft.class_11200;
import net.minecraft.class_11264;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({class_11264.class})
public class ClientWaypointHandlerMixin {
   @Shadow
   @Final
   private Map<Either<UUID, String>, class_11200> field_59989;

   @Inject(
      method = {"method_70956"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void sptest$ignoreUnknownWaypointUpdate(class_11200 waypoint, CallbackInfo ci) {
      if (waypoint == null) {
         ci.cancel();
      } else {
         Either<UUID, String> source = waypoint.method_70763();
         if (source == null || !this.field_59989.containsKey(source)) {
            ci.cancel();
         }
      }
   }
}
