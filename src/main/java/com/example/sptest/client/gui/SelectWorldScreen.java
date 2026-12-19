package com.example.sptest.client.gui;

import com.example.sptest.client.world.WorldSaveManager;
import com.example.sptest.client.world.WorldSwitchManager;
import java.util.List;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_4185;
import net.minecraft.class_437;

public class SelectWorldScreen extends class_437 {
   private static final int BW = 200;
   private int scrollOffset = 0;

   public SelectWorldScreen() {
      super(class_2561.method_43470("进入单人存档"));
   }

   protected void method_25426() {
      int cx = this.field_22789 / 2;
      List<WorldSaveManager.SaveEntry> saves = WorldSaveManager.rescan();
      int y = 50;
      int maxDisplay = 8;
      int end = Math.min(this.scrollOffset + maxDisplay, saves.size());

      for (int i = this.scrollOffset; i < end; i++) {
         WorldSaveManager.SaveEntry e = saves.get(i);
         String label = formatSaveEntry(e);
         this.method_37063(class_4185.method_46430(class_2561.method_43470(label), b -> {
            this.method_25419();
            WorldSwitchManager.enterSinglePlayer(e);
         }).method_46434(cx - 100, y, 170, 20).method_46431());
         this.method_37063(class_4185.method_46430(class_2561.method_43470("×"), b -> {
            WorldSaveManager.delete(e.id);
            this.method_41843();
         }).method_46434(cx + 100 - 25, y, 20, 20).method_46431());
         y += 24;
      }

      if (this.scrollOffset > 0) {
         this.method_37063(class_4185.method_46430(class_2561.method_43470("↑"), b -> {
            this.scrollOffset--;
            this.method_41843();
         }).method_46434(cx - 30, this.field_22790 - 50, 20, 20).method_46431());
      }

      if (end < saves.size()) {
         this.method_37063(class_4185.method_46430(class_2561.method_43470("↓"), b -> {
            this.scrollOffset++;
            this.method_41843();
         }).method_46434(cx + 10, this.field_22790 - 50, 20, 20).method_46431());
      }

      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("返回"), b -> this.field_22787.method_1507(new MainScreen()))
            .method_46434(cx - 100, this.field_22790 - 30, 200, 20)
            .method_46431()
      );
   }

   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      super.method_25394(context, mouseX, mouseY, delta);
      if (this.field_22793 != null) {
         context.method_27534(
            this.field_22793, class_2561.method_43470("选择存档 (" + WorldSaveManager.getSaves().size() + ")"), this.field_22789 / 2, 25, 16777215
         );
      }
   }

   private static String formatSaveEntry(WorldSaveManager.SaveEntry e) {
      if (e.isOriginal) {
         return "[原版] " + e.name;
      } else {
         String type = "flat".equalsIgnoreCase(e.worldType) ? "超平坦" : "默认";
         String suffix;
         if ("flat".equalsIgnoreCase(e.worldType)) {
            int n = e.flatLayers == null ? 0 : e.flatLayers.size();
            if (n == 0) {
               suffix = type + " x1";
            } else {
               String top = e.flatLayers.get(n - 1);
               String shortId = top.contains(":") ? top.substring(top.indexOf(58) + 1) : top;
               suffix = type + "[" + shortId + " x" + n + "]";
            }
         } else {
            String s = e.seed == null ? "" : e.seed.trim();
            suffix = type + (s.isEmpty() ? "[随机种子]" : "[seed=" + limit(s, 8) + "]");
         }

         return e.name + " (" + suffix + ")";
      }
   }

   private static String limit(String s, int n) {
      if (s == null) {
         return "";
      } else {
         return s.length() <= n ? s : s.substring(0, n) + "…";
      }
   }
}
