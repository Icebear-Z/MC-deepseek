package com.example.sptest.client.mixin;

import com.example.sptest.client.view.ViewManager;
import com.example.sptest.client.world.WorldSwitchManager;
import net.minecraft.class_2561;
import net.minecraft.class_266;
import net.minecraft.class_269;
import net.minecraft.class_310;
import net.minecraft.class_329;
import net.minecraft.class_332;
import net.minecraft.class_355;
import net.minecraft.class_8646;
import net.minecraft.class_9779;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {class_329.class},
   priority = 1000
)
public abstract class InGameHudMixin {
   @Shadow
   @Final
   private class_310 field_2035;
   @Shadow
   @Final
   private class_355 field_2015;

   @Inject(
      method = {"method_55804"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$renderServerPlayerList(class_332 context, class_9779 tickCounter, CallbackInfo ci) {
      if (WorldSwitchManager.isInSinglePlayer()) {
         if (!this.field_2035.field_1690.field_1907.method_1434()) {
            this.field_2015.method_1921(false);
            ci.cancel();
         } else {
            class_269 scoreboard = this.field_2035.field_1687.method_8428();
            class_266 scoreboardObjective = scoreboard.method_1189(class_8646.field_45156);
            this.field_2015.method_1921(true);
            context.method_71048();
            this.field_2015.method_1919(context, context.method_51421(), scoreboard, scoreboardObjective);
            ci.cancel();
         }
      }
   }

   @Inject(
      method = {"method_1753"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$onRenderHead(CallbackInfo ci) {
      if ((WorldSwitchManager.isEnteringSinglePlayer() || WorldSwitchManager.isInSinglePlayer())
         && (this.field_2035 == null || this.field_2035.field_1724 == null)) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_1736"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$hideCrosshair(class_332 context, class_9779 tickCounter, CallbackInfo ci) {
      if (ViewManager.isOverridden()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_1753"},
      at = {@At("RETURN")},
      require = 0
   )
   private void sptest$renderViewOverlay(class_332 context, class_9779 tickCounter, CallbackInfo ci) {
      if (ViewManager.isOverridden()) {
         String overlay = ViewManager.getOverlayText();
         if (!overlay.isEmpty() && this.field_2035 != null && this.field_2035.field_1772 != null) {
            class_2561 text = class_2561.method_43470(overlay);
            int textWidth = this.field_2035.field_1772.method_27525(text);
            int x = (context.method_51421() - textWidth) / 2;
            int y = 6;
            context.method_25294(x - 4, y - 3, x + textWidth + 4, y + 11, -1879048192);
            context.method_27535(this.field_2035.field_1772, text, x, y, 16777215);
         }
      }
   }
}
