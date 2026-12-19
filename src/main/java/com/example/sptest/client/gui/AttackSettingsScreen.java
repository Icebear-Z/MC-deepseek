package com.example.sptest.client.gui;

import com.example.sptest.client.alt.AltSettings;
import java.util.Locale;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_342;
import net.minecraft.class_357;
import net.minecraft.class_4185;
import net.minecraft.class_437;
import net.minecraft.class_7919;

public class AttackSettingsScreen extends class_437 {
   private final String altName;
   private class_342 passwordField;
   private String message = "";
   private double leftCpsValue;
   private double rightCpsValue;
   private double leftClickCpsValue;
   private class_342 attackCpsField;
   private class_342 rightCpsField;
   private class_342 leftClickCpsField;
   private long lastCpsSaveMs;

   public AttackSettingsScreen(String altName) {
      super(class_2561.method_43470("小号设置 - " + altName));
      this.altName = altName;
   }

   protected void method_25426() {
      int cx = this.field_22789 / 2;
      int top = this.field_22790 / 2 - 76;
      int lx = cx - 120;
      int rx = cx + 10;
      int colW = 110;
      this.leftCpsValue = AltSettings.getCps(this.altName);
      this.rightCpsValue = AltSettings.getRightClickCps(this.altName);
      this.leftClickCpsValue = AltSettings.getLeftClickCps(this.altName);
      this.passwordField = new class_342(this.field_22793, cx - 60, top, 74, 20, class_2561.method_43470("登录密码"));
      this.passwordField.method_1880(64);
      this.passwordField.method_1852(AltSettings.getPassword(this.altName));
      this.method_37063(this.passwordField);
      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("保存密码"), b -> this.savePassword())
            .method_46434(cx + 18, top, 42, 20)
            .method_46436(class_7919.method_47407(class_2561.method_43470("服务器要求输入密码时自动填写")))
            .method_46431()
      );
      class_357 leftSlider = new class_357(lx, top + 46, colW, 20, class_2561.method_43470(leftCpsText(this.leftCpsValue)), cpsToSlider(this.leftCpsValue)) {
         protected void method_25346() {
            this.method_25355(class_2561.method_43470(AttackSettingsScreen.leftCpsText(AttackSettingsScreen.this.leftCpsValue)));
         }

         protected void method_25344() {
            AttackSettingsScreen.this.leftCpsValue = AttackSettingsScreen.sliderToCps(this.field_22753);
            AttackSettingsScreen.this.saveCpsThrottled();
         }
      };
      leftSlider.method_47400(class_7919.method_47407(class_2561.method_43470("自动攻击（左键）的每秒点击次数")));
      this.method_37063(leftSlider);
      class_357 rightSlider = new class_357(rx, top + 46, colW, 20, class_2561.method_43470(rightCpsText(this.rightCpsValue)), cpsToSlider(this.rightCpsValue)) {
         protected void method_25346() {
            this.method_25355(class_2561.method_43470(AttackSettingsScreen.rightCpsText(AttackSettingsScreen.this.rightCpsValue)));
         }

         protected void method_25344() {
            AttackSettingsScreen.this.rightCpsValue = AttackSettingsScreen.sliderToCps(this.field_22753);
            AttackSettingsScreen.this.saveCpsThrottled();
         }
      };
      rightSlider.method_47400(class_7919.method_47407(class_2561.method_43470("自动右键的每秒点击次数，和左键独立")));
      this.method_37063(rightSlider);

      // ===== 新增：自动左键（打一切活体，没目标就空挥） =====
      class_357 leftClickSlider = new class_357(
            rx, top + 146, colW, 20,
            class_2561.method_43470(leftClickCpsText(this.leftClickCpsValue)),
            cpsToSlider(this.leftClickCpsValue)) {
         protected void method_25346() {
            this.method_25355(class_2561.method_43470(AttackSettingsScreen.leftClickCpsText(AttackSettingsScreen.this.leftClickCpsValue)));
         }

         protected void method_25344() {
            AttackSettingsScreen.this.leftClickCpsValue = AttackSettingsScreen.sliderToCps(this.field_22753);
            AttackSettingsScreen.this.saveCpsThrottled();
         }
      };
      leftClickSlider.method_47400(class_7919.method_47407(class_2561.method_43470("自动左键连点速度（不锁定目标，纯连点）")));
      this.method_37063(leftClickSlider);
      this.method_37063(
         class_4185.method_46430(
               class_2561.method_43470("自动左键: " + (AltSettings.isLeftClick(this.altName) ? "开" : "关")),
               b -> {
                  this.saveCps();
                  boolean enable = !AltSettings.isLeftClick(this.altName);
                  AltSettings.setLeftClick(this.altName, enable);
                  this.message = enable ? "自动左键已开启" : "自动左键已关闭";
                  this.method_41843();
               }
            )
            .method_46434(lx, top + 146, colW, 20)
            .method_46436(class_7919.method_47407(class_2561.method_43470("自动左键开关：一直左键连点，准星对着谁就打谁，不锁定不转向")))
            .method_46431()
      );

      // ===== 精确 CPS 输入框 =====
      this.attackCpsField = new class_342(this.field_22793, lx, top + 168, 54, 18, class_2561.method_43470("攻击 CPS"));
      this.attackCpsField.method_1880(16);
      this.attackCpsField.method_1852(String.format(Locale.ROOT, "%.2f", this.leftCpsValue));
      this.method_37063(this.attackCpsField);

      this.rightCpsField = new class_342(this.field_22793, lx + 58, top + 168, 54, 18, class_2561.method_43470("右键 CPS"));
      this.rightCpsField.method_1880(16);
      this.rightCpsField.method_1852(String.format(Locale.ROOT, "%.2f", this.rightCpsValue));
      this.method_37063(this.rightCpsField);

      this.leftClickCpsField = new class_342(this.field_22793, lx + 116, top + 168, 54, 18, class_2561.method_43470("自动左键 CPS"));
      this.leftClickCpsField.method_1880(16);
      this.leftClickCpsField.method_1852(String.format(Locale.ROOT, "%.2f", this.leftClickCpsValue));
      this.method_37063(this.leftClickCpsField);
      this.method_37063(
         class_4185.method_46430(
               class_2561.method_43470("目标: " + (AltSettings.getMode(this.altName) == AltSettings.AttackMode.NEAREST ? "最近" : "准星")),
               b -> {
                  this.saveCps();
                  AltSettings.setMode(
                     this.altName,
                     AltSettings.getMode(this.altName) == AltSettings.AttackMode.CROSSHAIR ? AltSettings.AttackMode.NEAREST : AltSettings.AttackMode.CROSSHAIR
                  );
                  this.method_41843();
               }
            )
            .method_46434(lx, top + 72, 54, 20)
            .method_46436(class_7919.method_47407(class_2561.method_43470("最近=自动找最近的敌对生物；准星=优先打准星目标")))
            .method_46431()
      );
      this.method_37063(class_4185.method_46430(class_2561.method_43470("攻击: " + (AltSettings.isAutoAttack(this.altName) ? "开" : "关")), b -> {
         this.saveCps();
         boolean enable = !AltSettings.isAutoAttack(this.altName);
         AltSettings.setAutoAttack(this.altName, enable);
         this.message = enable ? "自动攻击已开启" : "自动攻击已关闭";
         this.method_41843();
      }).method_46434(lx + 56, top + 72, 54, 20).method_46436(class_7919.method_47407(class_2561.method_43470("自动攻击（左键）开关"))).method_46431());
      this.method_37063(class_4185.method_46430(class_2561.method_43470("自动右键: " + (AltSettings.isRightClick(this.altName) ? "开" : "关")), b -> {
         this.saveCps();
         boolean enable = !AltSettings.isRightClick(this.altName);
         AltSettings.setRightClick(this.altName, enable);
         this.message = enable ? "自动右键已开启" : "自动右键已关闭";
         this.method_41843();
      }).method_46434(rx, top + 72, colW, 20).method_46436(class_7919.method_47407(class_2561.method_43470("自动右键（使用物品/方块/实体）开关，与左键独立"))).method_46431());
      this.method_37063(class_4185.method_46430(class_2561.method_43470("保存并返回"), b -> this.done()).method_46434(cx - 60, top + 98, 76, 20).method_46431());
      this.method_37063(class_4185.method_46430(class_2561.method_43470("停止"), b -> {
         this.saveCps();
         AltSettings.setAutoAttack(this.altName, false);
         AltSettings.setRightClick(this.altName, false);
         AltSettings.setLeftClick(this.altName, false);
         this.message = "已停止自动攻击 / 自动右键 / 自动左键";
         this.method_41843();
      }).method_46434(cx + 18, top + 98, 42, 20).method_46431());
      this.method_37063(class_4185.method_46430(class_2561.method_43470("返回"), b -> this.back()).method_46434(cx - 21, top + 122, 42, 20).method_46431());
   }

   private void savePassword() {
      AltSettings.setPassword(this.altName, this.passwordField == null ? "" : this.passwordField.method_1882());
      this.message = "登录密码已保存";
   }

   private void saveCps() {
      this.leftCpsValue = this.readCps(this.attackCpsField, this.leftCpsValue);
      this.rightCpsValue = this.readCps(this.rightCpsField, this.rightCpsValue);
      this.leftClickCpsValue = this.readCps(this.leftClickCpsField, this.leftClickCpsValue);
      AltSettings.setCps(this.altName, this.leftCpsValue);
      AltSettings.setRightClickCps(this.altName, this.rightCpsValue);
      AltSettings.setLeftClickCps(this.altName, this.leftClickCpsValue);
      this.lastCpsSaveMs = System.currentTimeMillis();
   }

   /** 读输入框里的 CPS，解析失败就沿用原值；范围 0.05 ~ 50。 */
   private double readCps(class_342 field, double fallback) {
      if (field == null) {
         return fallback;
      }
      try {
         double v = Double.parseDouble(field.method_1882().trim());
         return Math.max(0.05, Math.min(50.0, v));
      } catch (Exception e) {
         return fallback;
      }
   }

   private void saveCpsThrottled() {
      if (System.currentTimeMillis() - this.lastCpsSaveMs >= 250L) {
         this.saveCps();
      }
   }

   private void done() {
      AltSettings.setPassword(this.altName, this.passwordField == null ? "" : this.passwordField.method_1882());
      this.back();
   }

   private void back() {
      this.saveCps();
      if (this.field_22787 != null) {
         this.field_22787.method_1507(new AltScreen());
      }
   }

   public void method_25419() {
      this.back();
   }

   private static String leftCpsText(double cps) {
      return String.format(Locale.ROOT, "左键: %.2f CPS", cps);
   }

   private static String rightCpsText(double cps) {
      return String.format(Locale.ROOT, "右键: %.2f CPS", cps);
   }

   private static String leftClickCpsText(double cps) {
      return String.format(Locale.ROOT, "自动左键: %.2f CPS", cps);
   }

   private static double cpsToSlider(double cps) {
      double clamped = Math.max(0.05, Math.min(50.0, cps));
      return (clamped - 0.05) / 49.95;
   }

   private static double sliderToCps(double value) {
      double clamped = Math.max(0.0, Math.min(1.0, value));
      return 0.05 + clamped * 49.95;
   }

   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      super.method_25394(context, mouseX, mouseY, delta);
      if (this.field_22793 != null) {
         int cx = this.field_22789 / 2;
         int top = this.field_22790 / 2 - 76;
         int lx = cx - 120;
         int rx = cx + 10;
         context.method_27534(this.field_22793, class_2561.method_43470("小号设置 - " + this.altName), cx, top - 34, 16777215);
         context.method_27534(this.field_22793, class_2561.method_43470("登录密码：服务器要求登录时自动填写，留空 = 不自动登录"), cx, top - 12, 11184895);
         boolean hasPassword = !AltSettings.getPassword(this.altName).isEmpty();
         context.method_27534(
            this.field_22793, class_2561.method_43470(hasPassword ? "已设置密码：进服会自动登录" : "未设置密码：进服不会自动登录"), cx, top + 22, hasPassword ? 5635925 : 8947848
         );
         context.method_27535(this.field_22793, class_2561.method_43470("自动攻击（左键）"), lx, top + 34, 16755370);
         context.method_27535(this.field_22793, class_2561.method_43470("自动右键"), rx, top + 34, 11184895);
         context.method_27535(this.field_22793, class_2561.method_43470("自动左键（打活体）"), lx, top + 134, 11184895);
         context.method_27535(this.field_22793, class_2561.method_43470("精确 CPS 输入：攻击"), lx, top + 156, 8947848);
         context.method_27534(this.field_22793, class_2561.method_43470("滑块或下面输入框都能调（0.05-50 CPS），改完点保存 / 停止立即写入"), cx, top + 196, 8947848);
         if (!this.message.isEmpty()) {
            context.method_27534(this.field_22793, class_2561.method_43470(this.message), cx, top + 212, 11184810);
         }
      }
   }
}
