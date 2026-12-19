package com.example.sptest.client.gui;

import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_4185;
import net.minecraft.class_437;

public class MainScreen extends class_437 {
   private static final int BW = 150;

   public MainScreen() {
      super(class_2561.method_43470("单人测试"));
   }

   protected void method_25426() {
      int cx = this.field_22789 / 2;
      int y = this.field_22790 / 2 - 60;
      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("创建单人存档"), b -> this.safeSetScreen(new CreateWorldScreen()))
            .method_46434(cx - 75, y, 150, 20)
            .method_46431()
      );
      y += 26;
      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("进入单人存档"), b -> this.safeSetScreen(new SelectWorldScreen()))
            .method_46434(cx - 75, y, 150, 20)
            .method_46431()
      );
      y += 26;
      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("进入他人世界"), b -> this.safeSetScreen(new ConnectToWorldScreen()))
            .method_46434(cx - 75, y, 150, 20)
            .method_46431()
      );
      y += 26;
      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("小号 / 视角"), b -> this.safeSetScreen(new AltScreen())).method_46434(cx - 75, y, 150, 20).method_46431()
      );
      y += 26;
      this.method_37063(class_4185.method_46430(class_2561.method_43470("关闭"), b -> this.method_25419()).method_46434(cx - 75, y, 150, 20).method_46431());
   }

   private void safeSetScreen(class_437 s) {
      if (this.field_22787 != null) {
         this.field_22787.method_1507(s);
      }
   }

   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      super.method_25394(context, mouseX, mouseY, delta);
      if (this.field_22793 != null) {
         context.method_27534(this.field_22793, class_2561.method_43470("单人测试存档"), this.field_22789 / 2, 30, 16777215);
      }
   }
}
