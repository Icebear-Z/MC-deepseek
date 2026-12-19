package com.example.sptest.client.gui;

import com.example.sptest.client.world.WorldSwitchManager;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_4185;
import net.minecraft.class_437;

public class ReturnScreen extends class_437 {
   private static final int BW = 200;

   public ReturnScreen() {
      super(class_2561.method_43470("返回服务器"));
   }

   protected void method_25426() {
      int cx = this.field_22789 / 2;
      int y = this.field_22790 / 2 - 40;
      if (WorldSwitchManager.isRemoteWorld()) {
         this.method_37063(class_4185.method_46430(class_2561.method_43470("回到服务器"), b -> {
            this.method_25419();
            WorldSwitchManager.returnToServer(false);
         }).method_46434(cx - 100, y, 200, 20).method_46431());
         y += 26;
      } else {
         this.method_37063(class_4185.method_46430(class_2561.method_43470("保存并返回服务器"), b -> {
            this.method_25419();
            WorldSwitchManager.returnToServer(true);
         }).method_46434(cx - 100, y, 200, 20).method_46431());
         y += 26;
         this.method_37063(class_4185.method_46430(class_2561.method_43470("不保存返回服务器（销毁）"), b -> {
            this.method_25419();
            WorldSwitchManager.returnToServer(false);
         }).method_46434(cx - 100, y, 200, 20).method_46431());
         y += 26;
      }

      this.method_37063(class_4185.method_46430(class_2561.method_43470("取消"), b -> this.method_25419()).method_46434(cx - 100, y, 200, 20).method_46431());
   }

   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      super.method_25394(context, mouseX, mouseY, delta);
      if (this.field_22793 != null) {
         context.method_27534(this.field_22793, class_2561.method_43470("返回服务器"), this.field_22789 / 2, 30, 16777215);
      }
   }
}
