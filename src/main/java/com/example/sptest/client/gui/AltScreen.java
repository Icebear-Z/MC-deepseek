package com.example.sptest.client.gui;

import com.example.sptest.client.alt.AltManager;
import com.example.sptest.client.alt.AltSession;
import com.example.sptest.client.alt.AltSettings;
import com.example.sptest.client.alt.AltTakeoverManager;
import com.example.sptest.client.view.ViewManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_342;
import net.minecraft.class_4185;
import net.minecraft.class_437;
import net.minecraft.class_742;
import net.minecraft.class_7919;

public class AltScreen extends class_437 {
   private static final int MAX_ALTS = 4;
   private static final int MAX_PLAYERS = 6;
   private class_342 nameField;
   private int altPage = 0;
   private String pendingName = "";
   private String message = "";
   private int playerCount = 0;
   private final Map<String, class_4185> altButtons = new LinkedHashMap<>();
   private final Map<String, class_4185> intervalButtons = new LinkedHashMap<>();

   public AltScreen() {
      super(class_2561.method_43470("小号 / 视角"));
   }

   private int leftX() {
      return Math.max(6, this.field_22789 / 2 - 175);
   }

   private int rightX() {
      return this.leftX() + 196;
   }

   protected void method_25426() {
      this.altButtons.clear();
      this.intervalButtons.clear();
      List<String> names = AltManager.getNames();
      int maxPage = Math.max(0, (names.size() - 1) / 4);
      if (this.altPage > maxPage) {
         this.altPage = maxPage;
      }

      int lx = this.leftX();
      int rx = this.rightX();
      this.nameField = new class_342(this.field_22793, lx, 42, 88, 20, class_2561.method_43470("小号名字"));
      this.nameField.method_1880(16);
      this.nameField.method_1852(this.pendingName);
      this.method_37063(this.nameField);
      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("添加"), b -> this.addAlt())
            .method_46434(lx + 92, 42, 42, 20)
            .method_46436(class_7919.method_47407(class_2561.method_43470("添加离线小号（3-16 位字母/数字/下划线）")))
            .method_46431()
      );
      int start = this.altPage * 4;
      int end = Math.min(start + 4, names.size());
      int y = 68;

      for (int i = start; i < end; i++) {
         String name = names.get(i);
         class_4185 toggle = class_4185.method_46430(class_2561.method_43470(this.altLabel(name)), b -> this.toggleAlt(name))
            .method_46434(lx, y, 58, 20)
            .method_46436(class_7919.method_47407(class_2561.method_43470("连接 / 断开该小号")))
            .method_46431();
         this.altButtons.put(name, toggle);
         this.method_37063(toggle);
         class_4185 interval = class_4185.method_46430(class_2561.method_43470("设置"), b -> this.openAttackSettings(name))
            .method_46434(lx + 60, y, 30, 20)
            .method_46436(class_7919.method_47407(class_2561.method_43470("登录密码、点击速度、自动攻击/自动右键（* = 自动功能开启）")))
            .method_46431();
         this.intervalButtons.put(name, interval);
         this.method_37063(interval);
         class_4185 take = class_4185.method_46430(class_2561.method_43470("接管"), b -> this.takeOverAlt(name))
            .method_46434(lx + 92, y, 30, 20)
            .method_46436(class_7919.method_47407(class_2561.method_43470("切换成该小号，主号留在后台")))
            .method_46431();
         if (AltTakeoverManager.isActiveAlt(name)) {
            take.method_25355(class_2561.method_43470("接管中"));
            take.field_22763 = false;
         }

         this.method_37063(take);
         class_4185 view = class_4185.method_46430(class_2561.method_43470("视"), b -> this.viewTarget(name))
            .method_46434(lx + 124, y, 18, 20)
            .method_46436(class_7919.method_47407(class_2561.method_43470("观察并 WASD 控制该小号，不切换主号")))
            .method_46431();
         this.method_37063(view);
         this.method_37063(
            class_4185.method_46430(class_2561.method_43470("×"), b -> this.deleteAlt(name))
               .method_46434(lx + 144, y, 14, 20)
               .method_46436(class_7919.method_47407(class_2561.method_43470("删除小号并断开连接")))
               .method_46431()
         );
         this.method_37063(
            class_4185.method_46430(class_2561.method_43470("日记"), b -> {
               if (!AiDiaryScreen.open(this.field_22787, this, name)) {
                  this.message = "无法识别本地主号，不能打开日记";
               }
            }).method_46434(lx + 160, y, 32, 20)
               .method_46436(class_7919.method_47407(class_2561.method_43470("查看小号的本地日记（无需连接）")))
               .method_46431()
         );
         y += 24;
      }

      if (this.altPage > 0) {
         this.method_37063(class_4185.method_46430(class_2561.method_43470("↑"), b -> {
            this.altPage--;
            this.method_41843();
         }).method_46434(lx + 50, 166, 20, 20).method_46431());
      }

      if (end < names.size()) {
         this.method_37063(class_4185.method_46430(class_2561.method_43470("↓"), b -> {
            this.altPage++;
            this.method_41843();
         }).method_46434(lx + 74, 166, 20, 20).method_46431());
      }

      List<class_742> players = new ArrayList<>();
      if (this.field_22787 != null && this.field_22787.field_1687 != null) {
         for (class_742 player : this.field_22787.field_1687.method_18456()) {
            if (this.field_22787.field_1724 == null || player != this.field_22787.field_1724) {
               players.add(player);
            }
         }
      }

      this.playerCount = Math.min(players.size(), 6);
      int py = 42;

      for (int i = 0; i < this.playerCount; i++) {
         class_742 playerx = players.get(i);
         String playerName = playerx.method_7334().name();
         String label = playerName;
         if (ViewManager.isTarget(playerx.method_5667())) {
            label = playerName + " [当前]";
         }

         this.method_37063(
            class_4185.method_46430(class_2561.method_43470(label), b -> this.viewTarget(playerName)).method_46434(rx, py, 145, 20).method_46431()
         );
         py += 24;
      }

      int bottomY = this.field_22790 - 26;
      this.method_37063(class_4185.method_46430(class_2561.method_43470("回到自己"), b -> {
         ViewManager.setSelf();
         if (this.field_22787 != null) {
            this.field_22787.method_1507(null);
         }
      }).method_46434(this.field_22789 / 2 - 95, bottomY, 90, 20).method_46431());
      if (AltTakeoverManager.isActive()) {
         this.method_37063(
            class_4185.method_46430(class_2561.method_43470("返回主玩家"), b -> this.returnToMain())
               .method_46434(this.field_22789 / 2 - 55, bottomY - 24, 100, 20)
               .method_46431()
         );
      }

      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("返回"), b -> this.back()).method_46434(this.field_22789 / 2 + 5, bottomY, 90, 20).method_46431()
      );
   }

   public void method_25393() {
      super.method_25393();
      if (this.nameField != null) {
         this.pendingName = this.nameField.method_1882();
      }

      for (Entry<String, class_4185> entry : this.altButtons.entrySet()) {
         entry.getValue().method_25355(class_2561.method_43470(this.altLabel(entry.getKey())));
      }

      for (Entry<String, class_4185> entry : this.intervalButtons.entrySet()) {
         entry.getValue()
            .method_25355(class_2561.method_43470(!AltSettings.isAutoAttack(entry.getKey()) && !AltSettings.isRightClick(entry.getKey()) ? "设置" : "设置*"));
      }
   }

   private String altLabel(String name) {
      AltSession session = AltManager.getSession(name);
      String shortName = name.length() > 8 ? name.substring(0, 8) + ".." : name;
      String status;
      if (AltTakeoverManager.isActiveAlt(name)) {
         status = "接管中";
      } else if (session == null) {
         status = "未连";
      } else {
         status = switch (session.getState()) {
            case CONNECTING -> "连接中";
            case CONFIGURING -> "配置中";
            case PLAYING -> "在线";
            case CLOSED -> "已断开";
            case FAILED -> "失败";
         };
      }

      return shortName + " [" + status + "]";
   }

   private void addAlt() {
      String name = this.nameField == null ? "" : this.nameField.method_1882().trim();
      if (AltManager.add(name)) {
         this.message = "已添加 " + name;
         this.pendingName = "";
         if (this.nameField != null) {
            this.nameField.method_1852("");
         }
      } else {
         this.message = AltManager.getLastError();
      }

      this.method_41843();
   }

   private void openAttackSettings(String name) {
      if (this.field_22787 != null) {
         this.field_22787.method_1507(new AttackSettingsScreen(name));
      }
   }

   private void toggleAlt(String name) {
      AltSession session = AltManager.getSession(name);
      if (session != null && session.isAlive()) {
         this.message = AltManager.disconnect(name) ? "已断开 " + name : AltTakeoverManager.getLastMessage();
      } else if (AltManager.connect(name)) {
         this.message = "正在连接 " + name + "...";
      } else {
         this.message = AltManager.getLastError();
      }

      this.method_41843();
   }

   private void deleteAlt(String name) {
      this.message = AltManager.remove(name) ? "已删除 " + name : AltTakeoverManager.getLastMessage();
      this.method_41843();
   }

   private void viewTarget(String name) {
      if (AltTakeoverManager.isActive()) {
         this.message = "接管小号时不能使用观察视角，请先返回主玩家";
         this.method_41843();
      } else {
         if (ViewManager.setTargetByName(name)) {
            if (this.field_22787 != null) {
               this.field_22787.method_1507(null);
            }
         } else {
            this.message = "无法切换：" + name + " 未在当前世界加载";
            this.method_41843();
         }
      }
   }

   private void takeOverAlt(String name) {
      if (AltTakeoverManager.takeOver(name)) {
         this.message = AltTakeoverManager.getLastMessage();
      } else {
         this.message = AltTakeoverManager.getLastMessage();
         this.method_41843();
      }
   }

   private void returnToMain() {
      if (AltTakeoverManager.returnToMain()) {
         this.message = AltTakeoverManager.getLastMessage();
      } else {
         this.message = AltTakeoverManager.getLastMessage();
         this.method_41843();
      }
   }

   private void back() {
      if (this.field_22787 != null) {
         this.field_22787.method_1507(new MainScreen());
      }
   }

   public void method_25419() {
      this.back();
   }

   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      super.method_25394(context, mouseX, mouseY, delta);
      if (this.field_22793 != null) {
         int cx = this.field_22789 / 2;
         context.method_27534(this.field_22793, class_2561.method_43470("小号管理"), cx, 12, 16777215);
         context.method_27534(
            this.field_22793, class_2561.method_43470("名字=连接/断开 · 接管=切换成小号 · 视=观察控制 · 日记=离线查看 · ×=删除"), cx, this.field_22790 - 66, 7829367
         );
         context.method_27534(this.field_22793, class_2561.method_43470("Baritone 任务：/sptest alt baritone <名字> <任务>"), cx, this.field_22790 - 78, 7829367);
         context.method_27535(this.field_22793, class_2561.method_43470("小号（离线名）"), this.leftX(), 30, 11184895);
         context.method_27535(this.field_22793, class_2561.method_43470("在线玩家"), this.rightX(), 30, 11184895);
         if (this.playerCount == 0) {
            context.method_27535(this.field_22793, class_2561.method_43470("（暂无可视玩家）"), this.rightX(), 46, 8947848);
         }

         String current = "当前视角: " + ViewManager.getModeLabel();
         context.method_27535(this.field_22793, class_2561.method_43470(current), this.leftX(), this.field_22790 - 42, 16777096);
         if (this.message != null && !this.message.isEmpty()) {
            String limited = this.message.length() > 60 ? this.message.substring(0, 60) + "..." : this.message;
            context.method_27535(this.field_22793, class_2561.method_43470(limited), this.leftX(), this.field_22790 - 54, 11184810);
         }
      }
   }
}
