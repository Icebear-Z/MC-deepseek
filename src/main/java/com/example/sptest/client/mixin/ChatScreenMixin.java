package com.example.sptest.client.mixin;

import com.example.sptest.client.ai.AiRouter;
import com.example.sptest.client.alt.AltTakeoverManager;
import com.example.sptest.client.world.WorldSwitchManager;
import net.minecraft.class_310;
import net.minecraft.class_408;
import net.minecraft.class_634;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(
   value = {class_408.class},
   priority = 1000
)
public abstract class ChatScreenMixin {
   @Redirect(
      method = {"method_44056"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_634;method_45729(Ljava/lang/String;)V"
      ),
      require = 0
   )
   private void sptest$redirectChatMessage(class_634 handler, String content) {
      // 私聊模式：主人的公屏发言一律转成 /msg 发给鲸鲸（以 / 开头的原样发出）
      com.example.sptest.client.ai.AiConfig cfg = com.example.sptest.client.ai.AiConfig.get();
      if (content != null && !content.startsWith("/") && "private".equalsIgnoreCase(cfg.speechMode)) {
         String alt = com.example.sptest.client.alt.AltManager.firstOnlineName();
         if (alt != null && !alt.isBlank()) {
            if (handler != null) handler.method_45730("msg " + alt + " " + content);
            return;
         }
      }
      class_634 serverHandler = WorldSwitchManager.getServerNetworkHandler();
      if (WorldSwitchManager.isInSinglePlayer() && serverHandler != null) {
         serverHandler.method_45729(content);
      } else {
         handler.method_45729(content);
         class_310 client = class_310.method_1551();
         if (!AltTakeoverManager.isActive() && !WorldSwitchManager.isInSinglePlayer()
               && !WorldSwitchManager.isEnteringSinglePlayer() && handler == client.method_1562()) {
            AiRouter.offerLocal(client.method_1548().method_1676(), content);
         }
      }
   }
}
