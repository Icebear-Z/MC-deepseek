package com.example.sptest.client.mixin;

import com.example.sptest.client.world.WorldSwitchManager;
import net.minecraft.class_1066;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {class_1066.class},
   priority = 1000
)
public abstract class ServerResourcePackLoaderMixin {
   @Inject(
      method = {"method_55537()V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$keepServerPacks(CallbackInfo ci) {
      if (WorldSwitchManager.isEnteringSinglePlayer() || WorldSwitchManager.isInSinglePlayer() || WorldSwitchManager.isReturningToServer()) {
         System.out.println("[Sptest-Mixin] ServerResourcePackLoader.removeAll() 被拦截，保留服务器材质包");
         ci.cancel();
      }
   }
}
