package com.example.sptest.client.mixin;

import com.example.sptest.client.alt.ClientConnectionListenerAccessor;
import com.example.sptest.client.world.WorldSwitchManager;
import net.minecraft.class_2535;
import net.minecraft.class_2547;
import net.minecraft.class_2561;
import net.minecraft.class_9812;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {class_2535.class},
   priority = 1000
)
public class ClientConnectionMixin implements ClientConnectionListenerAccessor {
   @Shadow
   private class_2547 field_11652;

   @Override
   public void sptest$setPacketListener(class_2547 listener) {
      this.field_11652 = listener;
   }

   @Inject(
      method = {"method_10747(Lnet/minecraft/class_2561;)V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void onDisconnectText(class_2561 disconnectReason, CallbackInfo ci) {
      if (isProtecting()) {
         Object sc = WorldSwitchManager.getServerConnection();
         if (sc != null && (Object) this == sc) {
            System.out.println("[Sptest-Mixin] ✅ ClientConnection.disconnect(Text=" + disconnectReason + ") [serverConnection] 被拦截");
            ci.cancel();
         } else if (WorldSwitchManager.isInSinglePlayer() && WorldSwitchManager.isRemoteWorld() && sc != null && this != sc) {
            System.out.println("[Sptest-Mixin] ✅ 远程世界连接断开，回到原服务器: " + disconnectReason);
            ci.cancel();
            WorldSwitchManager.returnToServer(false);
         }
      }
   }

   @Inject(
      method = {"method_60924(Lnet/minecraft/class_9812;)V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void onDisconnectInfo(class_9812 disconnectionInfo, CallbackInfo ci) {
      if (isProtecting()) {
         Object sc = WorldSwitchManager.getServerConnection();
         if (sc != null && (Object) this == sc) {
            System.out.println("[Sptest-Mixin] ✅ ClientConnection.disconnect(Info) [serverConnection] 被拦截");
            ci.cancel();
         } else if (WorldSwitchManager.isInSinglePlayer() && WorldSwitchManager.isRemoteWorld() && sc != null && this != sc) {
            System.out.println("[Sptest-Mixin] ✅ 远程世界连接断开(Info)，回到原服务器");
            ci.cancel();
            WorldSwitchManager.returnToServer(false);
         }
      }
   }

   private static boolean isProtecting() {
      return WorldSwitchManager.isEnteringSinglePlayer() || WorldSwitchManager.isInSinglePlayer();
   }
}
