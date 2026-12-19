package com.example.sptest.client.gui;

import com.example.sptest.client.world.ConnectManager;
import java.util.List;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_342;
import net.minecraft.class_4185;
import net.minecraft.class_437;

public class ConnectToWorldScreen extends class_437 {
   private static final int BW = 220;
   private class_342 nameField;
   private class_342 ipField;
   private int scrollOffset = 0;

   public ConnectToWorldScreen() {
      super(class_2561.method_43470("进入他人世界"));
   }

   protected void method_25426() {
      int cx = this.field_22789 / 2;
      int y = 50;
      this.nameField = new class_342(this.field_22793, cx - 110, y, 220, 16, class_2561.method_43470("名称"));
      this.nameField.method_1880(50);
      this.nameField.method_47404(class_2561.method_43470("名称（可选）"));
      this.method_37063(this.nameField);
      y += 20;
      this.ipField = new class_342(this.field_22793, cx - 110, y, 110, 16, class_2561.method_43470("IP"));
      this.ipField.method_1880(100);
      this.ipField.method_47404(class_2561.method_43470("IP:端口（如 127.0.0.1:25565）"));
      this.method_37063(this.ipField);
      y += 20;
      this.method_37063(class_4185.method_46430(class_2561.method_43470("直连"), b -> this.doConnect()).method_46434(cx - 110, y, 100, 16).method_46431());
      this.method_37063(class_4185.method_46430(class_2561.method_43470("保存"), b -> this.doSave()).method_46434(cx - 110 + 110, y, 110, 16).method_46431());
      y += 24;
      List<ConnectManager.ServerEntry> list = ConnectManager.getServers();
      int maxDisplay = 6;
      int listY = y;
      int end = Math.min(this.scrollOffset + maxDisplay, list.size());

      for (int i = this.scrollOffset; i < end; i++) {
         ConnectManager.ServerEntry e = list.get(i);
         int idx = i;
         String label = e.name + " - " + e.address;
         this.method_37063(
            class_4185.method_46430(class_2561.method_43470(label), b -> ConnectManager.connect(e.address))
               .method_46434(cx - 110, listY, 195, 16)
               .method_46431()
         );
         this.method_37063(class_4185.method_46430(class_2561.method_43470("×"), b -> {
            ConnectManager.delete(idx);
            this.method_41843();
         }).method_46434(cx + 110 - 20, listY, 20, 16).method_46431());
         listY += 18;
      }

      if (this.scrollOffset > 0) {
         this.method_37063(class_4185.method_46430(class_2561.method_43470("↑"), b -> {
            this.scrollOffset--;
            this.method_41843();
         }).method_46434(cx - 30, this.field_22790 - 50, 20, 20).method_46431());
      }

      if (end < list.size()) {
         this.method_37063(class_4185.method_46430(class_2561.method_43470("↓"), b -> {
            this.scrollOffset++;
            this.method_41843();
         }).method_46434(cx + 10, this.field_22790 - 50, 20, 20).method_46431());
      }

      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("返回"), b -> this.field_22787.method_1507(new MainScreen()))
            .method_46434(cx - 110, this.field_22790 - 30, 220, 20)
            .method_46431()
      );
   }

   private void doConnect() {
      String ip = this.ipField.method_1882().trim();
      if (!ip.isEmpty()) {
         ConnectManager.connect(ip);
      }
   }

   private void doSave() {
      String ip = this.ipField.method_1882().trim();
      if (!ip.isEmpty()) {
         String name = this.nameField.method_1882().trim();
         ConnectManager.add(name, ip);
         this.nameField.method_1852("");
         this.ipField.method_1852("");
         this.method_41843();
      }
   }

   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      super.method_25394(context, mouseX, mouseY, delta);
      if (this.field_22793 != null) {
         context.method_27534(
            this.field_22793, class_2561.method_43470("进入他人世界 (" + ConnectManager.getServers().size() + ")"), this.field_22789 / 2, 25, 16777215
         );
      }
   }
}
