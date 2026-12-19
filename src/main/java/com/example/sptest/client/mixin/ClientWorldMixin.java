package com.example.sptest.client.mixin;

import com.example.sptest.client.world.WorldSwitchManager;
import net.minecraft.class_2561;
import net.minecraft.class_638;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {class_638.class},
   priority = 1000
)
public class ClientWorldMixin {
   @Inject(
      method = {"method_8525"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void onDisconnect(class_2561 reasonText, CallbackInfo ci) {
      if (WorldSwitchManager.isEnteringSinglePlayer() || WorldSwitchManager.isInSinglePlayer()) {
         System.out.println("[Sptest-Mixin] ✅ ClientWorld.disconnect(" + reasonText + ") 被拦截");
         ci.cancel();
      }
   }
}
