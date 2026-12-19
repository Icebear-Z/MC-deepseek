package com.example.sptest.client.mixin;

import com.example.sptest.client.world.WorldSwitchManager;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_2561;
import net.minecraft.class_364;
import net.minecraft.class_418;
import net.minecraft.class_4185;
import net.minecraft.class_437;
import net.minecraft.class_4185.class_4241;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {class_418.class},
   priority = 1000
)
public abstract class DeathScreenMixin {
   @Inject(
      method = {"method_25426"},
      at = {@At("TAIL")},
      require = 0
   )
   private void sptest$modifyDeathScreenButtons(CallbackInfo ci) {
      if (WorldSwitchManager.isInSinglePlayer()) {
         class_418 self = ((class_418)(Object) this);
         int centerX = self.field_22789 / 2;
         System.out.println("[Sptest-Mixin] DeathScreen.init: 修改按钮布局");
         List<class_4185> buttons = new ArrayList<>();

         for (class_364 child : self.method_25396()) {
            if (child instanceof class_4185 bw) {
               buttons.add(bw);
            }
         }

         if (!buttons.isEmpty()) {
            buttons.get(0).method_25355(class_2561.method_43471("sptest.menu.respawnInTest"));
         }

         if (buttons.size() > 1) {
            buttons.get(1).method_46419(self.field_22790 / 4 + 144);
         }

         this.addButton(
            self,
            class_2561.method_43471("sptest.menu.noSaveReturn"),
            centerX - 100,
            self.field_22790 / 4 + 96,
            button -> WorldSwitchManager.returnToServer(false)
         );
         this.addButton(
            self,
            class_2561.method_43471("sptest.menu.saveReturn"),
            centerX - 100,
            self.field_22790 / 4 + 120,
            button -> WorldSwitchManager.returnToServer(true)
         );
      }
   }

   private void addButton(class_437 self, class_2561 text, int x, int y, class_4241 action) {
      try {
         Method m = class_437.class.getDeclaredMethod("addDrawableChild", class_364.class);
         m.setAccessible(true);
         m.invoke(self, class_4185.method_46430(text, action).method_46434(x, y, 200, 20).method_46431());
      } catch (Throwable var7) {
         System.err.println("[Sptest] 添加按钮失败: " + var7.getMessage());
      }
   }

   @Inject(
      method = {"method_22364"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$onQuitLevel(CallbackInfo ci) {
      if (WorldSwitchManager.isInSinglePlayer()) {
         System.out.println("[Sptest-Mixin] DeathScreen.quitLevel: 退出到标题屏幕");
         WorldSwitchManager.fullQuitToTitle();
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_47940"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$onTitleScreenButtonClicked(CallbackInfo ci) {
      if (WorldSwitchManager.isInSinglePlayer()) {
         System.out.println("[Sptest-Mixin] DeathScreen.onTitleScreenButtonClicked: 退出到标题屏幕");
         WorldSwitchManager.fullQuitToTitle();
         ci.cancel();
      }
   }
}
