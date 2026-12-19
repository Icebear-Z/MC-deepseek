package com.example.sptest.client.gui;

import com.example.sptest.client.world.WorldSaveManager;
import com.example.sptest.client.world.WorldSwitchManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_342;
import net.minecraft.class_4185;
import net.minecraft.class_437;

public class CreateWorldScreen extends class_437 {
   private static final int BW = 240;
   private static final int MAX_FLAT_LAYERS = 64;
   private class_342 nameField;
   private class_342 seedField;
   private String worldType = "flat";
   private boolean antiAfk = false;
   private final List<String> flatLayerBlocks = new ArrayList<>();
   private int layerScrollOffset = 0;

   public CreateWorldScreen() {
      super(class_2561.method_43470("创建单人存档"));
      this.flatLayerBlocks.add("minecraft:smooth_stone");
   }

   protected void method_25426() {
      int cx = this.field_22789 / 2;
      int y = 50;
      this.nameField = this.makeField(cx, y, 240, "名称", "测试世界");
      this.nameField.method_1880(32);
      this.method_25429(this.nameField);
      this.method_37063(this.nameField);
      y += 30;
      this.method_37063(class_4185.method_46430(class_2561.method_43470("世界类型: " + ("flat".equals(this.worldType) ? "超平坦" : "默认")), b -> {
         this.worldType = "flat".equals(this.worldType) ? "default" : "flat";
         this.method_41843();
      }).method_46434(cx - 120, y, 240, 20).method_46431());
      y += 26;
      if ("default".equals(this.worldType)) {
         this.seedField = this.makeField(cx, y, 240, "种子(留空=随机)", "");
         this.seedField.method_1880(64);
         this.method_25429(this.seedField);
         this.method_37063(this.seedField);
         y += 30;
      } else {
         y = this.renderFlatLayersEditor(cx, y);
      }

      this.method_37063(class_4185.method_46430(class_2561.method_43470("防踢: " + (this.antiAfk ? "开" : "关")), b -> {
         this.antiAfk = !this.antiAfk;
         this.method_41843();
      }).method_46434(cx - 120, y, 240, 20).method_46431());
      y += 26;
      this.method_37063(class_4185.method_46430(class_2561.method_43470("创建并进入"), b -> this.createAndEnter()).method_46434(cx - 120, y, 240, 20).method_46431());
      y += 24;
      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("返回"), b -> this.field_22787.method_1507(new MainScreen()))
            .method_46434(cx - 120, y, 240, 20)
            .method_46431()
      );
   }

   private int renderFlatLayersEditor(int cx, int startY) {
      int y = startY;
      int maxDisplay = 6;
      int total = this.flatLayerBlocks.size();
      int end = Math.min(this.layerScrollOffset + maxDisplay, total);
      if (this.field_22793 != null) {
         this.drawLabel(cx, startY - 12, "超平坦方块层 (自下而上，共" + total + "层)");
      }

      for (int i = this.layerScrollOffset; i < end; i++) {
         String idxLabel = "#" + (i + 1) + (i == 0 ? " (底)" : (i == total - 1 ? " (顶)" : ""));
         if (this.field_22793 != null) {
            this.drawLabel(cx - 120 - 80, y + 5, idxLabel);
         }

         String curVal = this.flatLayerBlocks.get(i);
         class_342 tf = this.makeField(cx, y, 180, "方块id (如 minecraft:grass_block)", curVal);
         tf.method_1880(48);
         int fi = i;
         tf.method_1863(s -> this.flatLayerBlocks.set(fi, s == null ? "" : s.trim()));
         this.method_25429(tf);
         this.method_37063(tf);
         if (total > 1) {
            this.method_37063(class_4185.method_46430(class_2561.method_43470("×"), b -> {
               if (this.flatLayerBlocks.size() > 1) {
                  this.flatLayerBlocks.remove(fi);
                  if (this.layerScrollOffset > 0 && this.layerScrollOffset >= this.flatLayerBlocks.size()) {
                     this.layerScrollOffset = Math.max(0, this.flatLayerBlocks.size() - maxDisplay);
                  }

                  this.method_41843();
               }
            }).method_46434(cx + 120 - 25, y, 20, 20).method_46431());
         }

         y += 24;
      }

      y += 2;
      int btnX = cx - 120;
      if (this.layerScrollOffset > 0) {
         this.method_37063(class_4185.method_46430(class_2561.method_43470("↑"), b -> {
            this.layerScrollOffset--;
            this.method_41843();
         }).method_46434(btnX, y, 20, 20).method_46431());
      }

      btnX += 24;
      if (end < total) {
         this.method_37063(class_4185.method_46430(class_2561.method_43470("↓"), b -> {
            this.layerScrollOffset++;
            this.method_41843();
         }).method_46434(btnX, y, 20, 20).method_46431());
         btnX += 24;
      }

      if (total < 64) {
         int insertAt = Math.min(end, total);
         this.method_37063(class_4185.method_46430(class_2561.method_43470("+ 下方插入层"), b -> {
            this.flatLayerBlocks.add(Math.min(insertAt, this.flatLayerBlocks.size()), "minecraft:smooth_stone");
            this.method_41843();
         }).method_46434(btnX, y, 90, 20).method_46431());
         btnX += 94;
         this.method_37063(class_4185.method_46430(class_2561.method_43470("+ 顶层添加"), b -> {
            this.flatLayerBlocks.add("minecraft:smooth_stone");
            if (this.flatLayerBlocks.size() > maxDisplay) {
               this.layerScrollOffset = this.flatLayerBlocks.size() - maxDisplay;
            }

            this.method_41843();
         }).method_46434(btnX, y, 90, 20).method_46431());
      }

      return y + 30;
   }

   private void createAndEnter() {
      String name = this.nameField.method_1882().trim();
      if (name.isEmpty()) {
         name = "测试世界";
      }

      WorldSaveManager.SaveEntry entry;
      if ("flat".equals(this.worldType)) {
         List<String> layers = new ArrayList<>();

         for (String s : this.flatLayerBlocks) {
            String bid = s == null ? "" : s.trim();
            if (bid.isEmpty()) {
               bid = "minecraft:smooth_stone";
            }

            if (!bid.contains(":")) {
               bid = "minecraft:" + bid;
            }

            layers.add(bid);
            if (layers.size() >= 64) {
               break;
            }
         }

         if (layers.isEmpty()) {
            layers.add("minecraft:smooth_stone");
         }

         entry = WorldSaveManager.createFlat(name, layers, this.antiAfk);
      } else {
         String seed = this.seedField == null ? "" : this.seedField.method_1882();
         entry = WorldSaveManager.createDefault(name, seed, this.antiAfk);
      }

      this.method_25419();
      WorldSwitchManager.enterSinglePlayer(entry);
   }

   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      super.method_25394(context, mouseX, mouseY, delta);
      if (this.field_22793 != null) {
         int cx = this.field_22789 / 2;
         context.method_27534(this.field_22793, class_2561.method_43470("创建单人存档"), this.field_22789 / 2, 25, 16777215);
         context.method_27535(this.field_22793, class_2561.method_43470("名称:"), cx - 120 - 40, 55, 16777215);
         if ("default".equals(this.worldType)) {
            context.method_27535(this.field_22793, class_2561.method_43470("种子:"), cx - 120 - 40, 105, 16777215);
         }
      }
   }

   private class_342 makeField(int cx, int y, int w, String hint, String def) {
      class_342 tf = new class_342(this.field_22793, cx - w / 2, y, w, 20, class_2561.method_43470(hint));
      if (def != null) {
         tf.method_1852(def);
      }

      return tf;
   }

   private void drawLabel(int cx, int y, String s) {
      if (this.field_22793 != null) {
         ;
      }
   }
}
