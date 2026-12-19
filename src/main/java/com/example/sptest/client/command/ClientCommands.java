package com.example.sptest.client.command;

import com.example.sptest.client.alt.AltBaritoneManager;
import com.example.sptest.client.alt.AltManager;
import com.example.sptest.client.alt.AltSession;
import com.example.sptest.client.alt.AltSettings;
import com.example.sptest.client.alt.AltTakeoverManager;
import com.example.sptest.client.ai.AiAgent;
import com.example.sptest.client.ai.AiConfig;
import com.example.sptest.client.ai.AiRouter;
import com.example.sptest.client.gui.AiDiaryScreen;
import com.example.sptest.client.gui.AltScreen;
import com.example.sptest.client.view.ViewManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.class_2561;
import net.minecraft.class_310;

public final class ClientCommands {
   private ClientCommands() {
   }

   public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
      LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommandManager.literal("sptest");
      LiteralArgumentBuilder<FabricClientCommandSource> alt = ClientCommandManager.literal("alt");
      alt.then(ClientCommandManager.literal("add").then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(ClientCommands::addAlt)));
      alt.then(
         ClientCommandManager.literal("remove").then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(ClientCommands::removeAlt))
      );
      alt.then(
         ClientCommandManager.literal("connect").then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(ClientCommands::connectAlt))
      );
      alt.then(
         ClientCommandManager.literal("disconnect")
            .then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(ClientCommands::disconnectAlt))
      );
      alt.then(ClientCommandManager.literal("list").executes(ClientCommands::listAlts));
      alt.then(
         ClientCommandManager.literal("cmd")
            .then(
               ClientCommandManager.argument("name", StringArgumentType.word())
                  .then(ClientCommandManager.argument("command", StringArgumentType.greedyString()).executes(ClientCommands::altCommand))
            )
      );
      alt.then(
         ClientCommandManager.literal("take").then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(ClientCommands::takeOverAlt))
      );
      alt.then(ClientCommandManager.literal("return").executes(ClientCommands::returnFromAlt));
      alt.then(
         ClientCommandManager.literal("chat")
            .then(
               ClientCommandManager.argument("name", StringArgumentType.word())
                  .then(ClientCommandManager.argument("message", StringArgumentType.greedyString()).executes(ClientCommands::altChat))
            )
      );
      alt.then(ClientCommandManager.literal("use").then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(ClientCommands::altUse)));
      alt.then(
         ClientCommandManager.literal("baritone")
            .then(
               ((RequiredArgumentBuilder)ClientCommandManager.argument("name", StringArgumentType.word()).executes(ClientCommands::altBaritoneStatus))
                  .then(ClientCommandManager.argument("command", StringArgumentType.greedyString()).executes(ClientCommands::altBaritoneTask))
            )
      );
      LiteralArgumentBuilder<FabricClientCommandSource> altAttack = ClientCommandManager.literal("attack");
      altAttack.then(
         ((RequiredArgumentBuilder)ClientCommandManager.argument("name", StringArgumentType.word())
               .executes(ctx -> altAttackOnce(ctx, AltSettings.AttackMode.NEAREST)))
            .then(
               ClientCommandManager.argument("mode", StringArgumentType.word())
                  .executes(ctx -> altAttackOnce(ctx, AltSettings.AttackMode.parse(StringArgumentType.getString(ctx, "mode"))))
            )
      );
      alt.then(altAttack);
      LiteralArgumentBuilder<FabricClientCommandSource> autoAttack = ClientCommandManager.literal("autoattack");
      autoAttack.then(
         ((RequiredArgumentBuilder)((RequiredArgumentBuilder)((RequiredArgumentBuilder)((RequiredArgumentBuilder)ClientCommandManager.argument(
                           "name", StringArgumentType.word()
                        )
                        .executes(ClientCommands::altAutoAttackStatus))
                     .then(ClientCommandManager.literal("on").executes(ctx -> setAltAutoAttack(ctx, true))))
                  .then(ClientCommandManager.literal("off").executes(ctx -> setAltAutoAttack(ctx, false))))
               .then(
                  ClientCommandManager.literal("interval")
                     .then(ClientCommandManager.argument("ms", IntegerArgumentType.integer(20, 20000)).executes(ClientCommands::setAltAutoAttackInterval))
               ))
            .then(
               ClientCommandManager.literal("mode")
                  .then(ClientCommandManager.argument("mode", StringArgumentType.word()).executes(ClientCommands::setAltAutoAttackMode))
            )
      );
      alt.then(autoAttack);
      alt.then(
         ClientCommandManager.literal("password")
            .then(
               ClientCommandManager.argument("name", StringArgumentType.word())
                  .then(ClientCommandManager.argument("password", StringArgumentType.greedyString()).executes(ClientCommands::setAltPassword))
            )
      );
      root.then(alt);
      LiteralArgumentBuilder<FabricClientCommandSource> main = ClientCommandManager.literal("main");
      main.then(
         ClientCommandManager.literal("cmd")
            .then(ClientCommandManager.argument("command", StringArgumentType.greedyString()).executes(ClientCommands::mainCommand))
      );
      main.then(
         ClientCommandManager.literal("chat")
            .then(ClientCommandManager.argument("message", StringArgumentType.greedyString()).executes(ClientCommands::mainChat))
      );
      main.then(ClientCommandManager.literal("use").executes(ClientCommands::mainUse));
      main.then(ClientCommandManager.literal("attack").executes(ClientCommands::mainAttack));
      root.then(main);
      LiteralArgumentBuilder<FabricClientCommandSource> view = ClientCommandManager.literal("view");
      view.then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(ClientCommands::viewTarget));
      root.then(view);
      LiteralArgumentBuilder<FabricClientCommandSource> autologin = (LiteralArgumentBuilder<FabricClientCommandSource>)ClientCommandManager.literal("autologin")
         .executes(ctx -> {
            String cmd = AltTakeoverManager.getAutoLoginCommand();
            if (cmd.isEmpty()) {
               ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("大号后台挂机自动登录指令：未设置（/sptest autologin login 密码）"));
            } else {
               ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("大号后台挂机自动登录指令：" + cmd));
            }

            return 1;
         });
      autologin.then(ClientCommandManager.argument("command", StringArgumentType.greedyString()).executes(ctx -> {
         String command = StringArgumentType.getString(ctx, "command");
         if (!AltTakeoverManager.setAutoLoginCommand(command)) {
            ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("保存自动登录指令失败"));
            return 0;
         } else {
            String now = AltTakeoverManager.getAutoLoginCommand();
            if (now.isEmpty()) {
               ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已清除大号自动登录指令"));
            } else {
               ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已设置大号自动登录指令：" + now));
            }

            return 1;
         }
      }));
      root.then(autologin);
      root.then(ClientCommandManager.literal("gui").executes(ctx -> {
         class_310 client = ((FabricClientCommandSource)ctx.getSource()).getClient();
         client.method_1507(new AltScreen());
         return 1;
      }));
      LiteralArgumentBuilder<FabricClientCommandSource> ai = ClientCommandManager.literal("ai");
      ai.then(ClientCommandManager.literal("diary").then(ClientCommandManager.argument("name", StringArgumentType.word())
            .suggests((ctx, builder) -> {
               String prefix = builder.getRemainingLowerCase();
               for (String name : AltManager.getNames()) {
                  if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) builder.suggest(name);
               }
               return builder.buildFuture();
            }).executes(ClientCommands::openAiDiary)));
      ai.then(ClientCommandManager.literal("on").executes(ctx -> {
         AiConfig cfg = AiConfig.get();
         cfg.enabled = true;
         AiConfig.save();
         reply(ctx.getSource(), "AI 已开启（模型 " + cfg.effectiveModel() + "，端点 " + cfg.baseUrl + "）");
         return 1;
      }));
      ai.then(ClientCommandManager.literal("off").executes(ctx -> {
         AiConfig cfg = AiConfig.get();
         cfg.enabled = false;
         AiRouter.stopAll();
         AiConfig.save();
         reply(ctx.getSource(), "AI 已关闭");
         return 1;
      }));
      ai.then(ClientCommandManager.literal("key")
            .then(ClientCommandManager.argument("value", StringArgumentType.greedyString()).executes(ctx -> {
         AiConfig cfg = AiConfig.get();
         cfg.apiKey = StringArgumentType.getString(ctx, "value").trim();
         AiConfig.save();
         reply(ctx.getSource(), "API key 已保存（" + cfg.apiKey.length() + " 字符）");
         return 1;
      })));
      ai.then(ClientCommandManager.literal("url")
            .then(ClientCommandManager.argument("value", StringArgumentType.greedyString()).executes(ctx -> {
         AiConfig cfg = AiConfig.get();
         cfg.baseUrl = StringArgumentType.getString(ctx, "value").trim();
         AiConfig.save();
         AiConfig.load();
         reply(ctx.getSource(), "端点已保存: " + AiConfig.get().baseUrl);
         return 1;
      })));
      ai.then(ClientCommandManager.literal("model")
            .then(ClientCommandManager.argument("value", StringArgumentType.greedyString()).executes(ctx -> {
         AiConfig cfg = AiConfig.get();
         cfg.model = StringArgumentType.getString(ctx, "value").trim();
         cfg.officialDeepSeekPro = false;
         AiConfig.save();
         reply(ctx.getSource(), "模型已保存: " + cfg.effectiveModel());
         return 1;
      })));
      ai.then(ClientCommandManager.literal("status").executes(ctx -> {
         AiConfig cfg = AiConfig.get();
         reply(ctx.getSource(), "AI " + (cfg.enabled ? "开" : "关")
               + " | " + cfg.effectiveModel() + " @ " + cfg.baseUrl
               + " | key " + (cfg.apiKey == null || cfg.apiKey.isBlank() ? "未设置" : "已设置")
               + " | 小号 AI " + AiRouter.count());
         for (AltSession s : AltManager.getSessions()) {
            AiAgent agent = AiRouter.get(s.getName());
            if (agent != null) {
               reply(ctx.getSource(), "  - " + s.getName() + ": " + agent.status());
            }
         }
         return 1;
      }));
      ai.then(ClientCommandManager.literal("stop").executes(ctx -> {
         AiRouter.stopAll();
         reply(ctx.getSource(), "所有小号 AI 已停手");
         return 1;
      }));
      ai.then(ClientCommandManager.literal("say")
            .then(ClientCommandManager.argument("name", StringArgumentType.word())
                  .then(ClientCommandManager.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
         String name = StringArgumentType.getString(ctx, "name");
         String text = StringArgumentType.getString(ctx, "text");
         AltSession s = AltManager.getSession(name);
         if (s == null) {
            reply(ctx.getSource(), "没有这个号: " + name);
            return 0;
         }
         boolean ok = s.sendChat(text);
         reply(ctx.getSource(), ok ? "已让小号说话" : "发送失败（小号不在游戏中）");
         return ok ? 1 : 0;
      }))));
      ai.then(ClientCommandManager.literal("ask")
            .then(ClientCommandManager.argument("name", StringArgumentType.word())
                  .then(ClientCommandManager.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
         String name = StringArgumentType.getString(ctx, "name");
         AiAgent agent = AiRouter.get(name);
         if (agent == null || !agent.ask(StringArgumentType.getString(ctx, "text"))) {
            reply(ctx.getSource(), "无法交给 " + name + "：请确认 AI 已开启且小号可在后台控制");
            return 0;
         }
         reply(ctx.getSource(), "已交给 " + name + " 的 AI");
         return 1;
      }))));
      ai.then(ClientCommandManager.literal("allow")
            .then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(ctx -> {
         String name = StringArgumentType.getString(ctx, "name");
         AiConfig cfg = AiConfig.get();
         if (cfg.allowedPlayers == null) {
            cfg.allowedPlayers = new java.util.ArrayList<>();
         }
         if (!cfg.allowedPlayers.contains(name)) {
            cfg.allowedPlayers.add(name);
         }
         AiConfig.save();
         reply(ctx.getSource(), "已授权 " + name + "（当前：" + cfg.allowedPlayers + "）");
         return 1;
      })));
      ai.then(ClientCommandManager.literal("unallow")
            .then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(ctx -> {
         String name = StringArgumentType.getString(ctx, "name");
         AiConfig cfg = AiConfig.get();
         if (cfg.allowedPlayers != null) {
            cfg.allowedPlayers.removeIf(n -> n.equalsIgnoreCase(name));
         }
         AiConfig.save();
         reply(ctx.getSource(), "已取消 " + name + "（当前：" + cfg.allowedPlayers + "）");
         return 1;
      })));
      ai.then(ClientCommandManager.literal("reload").executes(ctx -> {
         AiConfig.load();
         com.example.sptest.client.ai.AiDynamicSkills.reload();
         reply(ctx.getSource(), "配置和技能已重新读取");
         return 1;
      }));
      ai.then(ClientCommandManager.literal("allowlist").executes(ctx -> {
         reply(ctx.getSource(), "授权名单：" + AiConfig.get().allowedPlayers);
         return 1;
      }));
      ai.then(ClientCommandManager.literal("msg")
            .executes(ctx -> setSpeechMode(ctx.getSource(), "private")));
      ai.then(ClientCommandManager.literal("private")
            .executes(ctx -> setSpeechMode(ctx.getSource(), "private")));
      ai.then(ClientCommandManager.literal("hud")
         .then(ClientCommandManager.literal("on").executes(ctx -> setHud(ctx.getSource(), true)))
         .then(ClientCommandManager.literal("off").executes(ctx -> setHud(ctx.getSource(), false)))
         .executes(ctx -> setHud(ctx.getSource(), !AiConfig.get().hudVisible)));      ai.then(ClientCommandManager.literal("public")
            .executes(ctx -> setSpeechMode(ctx.getSource(), "public")));
      root.then(ai);

      dispatcher.register(root);
   }

   private static int openAiDiary(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      FabricClientCommandSource source = ctx.getSource();
      class_310 client = source.getClient();
      if (!AltManager.isAlt(name)) {
         source.sendError(class_2561.method_43470("没有这个小号: " + name));
         return 0;
      }
      if (!AiDiaryScreen.canOpen(client, name)) {
         source.sendError(class_2561.method_43470("无法识别本地主号，不能打开日记"));
         return 0;
      }
      // Chat closes immediately after executing the command. Open on the next client task.
      client.method_63588(() -> AiDiaryScreen.open(client, null, name));
      return 1;
   }

   private static int setHud(FabricClientCommandSource source, boolean visible) {
      AiConfig cfg = AiConfig.get();
      cfg.hudVisible = visible;
      AiConfig.save();
      reply(source, "HUD 面板 = " + (visible ? "开" : "关"));
      return 1;
   }

   private static int setSpeechMode(FabricClientCommandSource source, String mode) {
      AiConfig cfg = AiConfig.get();
      cfg.speechMode = mode;
      AiConfig.save();
      reply(source, "说话模式 = " + ("private".equals(mode) ? "私聊(/msg)" : "公屏"));
      return 1;
   }

   private static void reply(FabricClientCommandSource source, String message) {
      source.sendFeedback(class_2561.method_43470("[Sptest-AI] " + message));
   }

   private static int addAlt(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if (AltManager.add(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已添加小号: " + name + "（用 /sptest alt connect " + name + " 连接）"));
         return 1;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470(AltManager.getLastError()));
         return 0;
      }
   }

   private static int removeAlt(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if (!AltManager.isAlt(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("没有这个小号: " + name));
         return 0;
      } else {
         AltManager.remove(name);
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已删除小号并断开连接: " + name));
         return 1;
      }
   }

   private static int connectAlt(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if (AltManager.connect(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("正在连接小号 " + name + "（离线用户名，同 IP）..."));
         return 1;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470(AltManager.getLastError()));
         return 0;
      }
   }

   private static int disconnectAlt(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if (!AltManager.disconnect(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470(AltTakeoverManager.getLastMessage()));
         return 0;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已断开小号: " + name));
         return 1;
      }
   }

   private static int takeOverAlt(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if (AltTakeoverManager.takeOver(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470(AltTakeoverManager.getLastMessage()));
         return 1;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470(AltTakeoverManager.getLastMessage()));
         return 0;
      }
   }

   private static int returnFromAlt(CommandContext<FabricClientCommandSource> ctx) {
      if (AltTakeoverManager.returnToMain()) {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470(AltTakeoverManager.getLastMessage()));
         return 1;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470(AltTakeoverManager.getLastMessage()));
         return 0;
      }
   }

   private static int altCommand(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      String command = StringArgumentType.getString(ctx, "command");
      AltSession session = AltManager.getSession(name);
      if (session == null || session.getState() != AltSession.State.PLAYING) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("小号 " + name + " 当前不在线"));
         return 0;
      } else if (!session.sendCommand(command)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("指令发送失败：小号尚未进入世界"));
         return 0;
      } else {
         String shown = command.startsWith("/") ? command : "/" + command;
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已用小号 " + name + " 发送: " + shown));
         return 1;
      }
   }

   private static int altChat(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      String message = StringArgumentType.getString(ctx, "message");
      AltSession session = AltManager.getSession(name);
      if (session == null || session.getState() != AltSession.State.PLAYING) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("小号 " + name + " 当前不在线"));
         return 0;
      } else if (!session.sendChat(message)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("聊天发送失败：小号尚未进入世界"));
         return 0;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已用小号 " + name + " 发送聊天: " + message));
         return 1;
      }
   }

   private static int altUse(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      AltSession session = AltManager.getSession(name);
      if (session == null || session.getState() != AltSession.State.PLAYING) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("小号 " + name + " 当前不在线"));
         return 0;
      } else if (!session.useItem()) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("使用物品失败：小号世界尚未就绪"));
         return 0;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("小号 " + name + " 已使用手中物品"));
         return 1;
      }
   }

   private static int altBaritoneStatus(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if (!AltManager.isAlt(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("没有这个小号: " + name));
         return 0;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470(AltBaritoneManager.describe(name)));
         return 1;
      }
   }

   private static int altBaritoneTask(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if (!AltManager.isAlt(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("没有这个小号: " + name));
         return 0;
      } else {
         String command = StringArgumentType.getString(ctx, "command");
         String result = AltBaritoneManager.execute(name, command);
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470(result));
         return 1;
      }
   }

   private static int altAttackOnce(CommandContext<FabricClientCommandSource> ctx, AltSettings.AttackMode mode) {
      String name = StringArgumentType.getString(ctx, "name");
      AltSession session = AltManager.getSession(name);
      if (session == null || session.getState() != AltSession.State.PLAYING) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("小号 " + name + " 当前不在线"));
         return 0;
      } else if (!session.attackOnce(mode)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("小号 " + name + " 没有可攻击目标（" + mode.getLabel() + "）"));
         return 0;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("小号 " + name + " 已攻击（" + mode.getLabel() + "）"));
         return 1;
      }
   }

   private static int altAutoAttackStatus(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if (!AltManager.isAlt(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("没有这个小号: " + name));
         return 0;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470(altAttackDescription(name)));
         return 1;
      }
   }

   private static String altAttackDescription(String name) {
      return "小号 "
         + name
         + " 自动攻击: "
         + (AltSettings.isAutoAttack(name) ? "开" : "关")
         + "，速度 "
         + String.format(Locale.ROOT, "%.2f", AltSettings.getCps(name))
         + " CPS，目标 "
         + AltSettings.getMode(name).getLabel()
         + "；自动右键: "
         + (AltSettings.isRightClick(name) ? "开" : "关")
         + "，速度 "
         + String.format(Locale.ROOT, "%.2f", AltSettings.getRightClickCps(name))
         + " CPS";
   }

   private static int setAltAutoAttack(CommandContext<FabricClientCommandSource> ctx, boolean enabled) {
      String name = StringArgumentType.getString(ctx, "name");
      if (!AltManager.isAlt(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("没有这个小号: " + name));
         return 0;
      } else {
         AltSettings.setAutoAttack(name, enabled);
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470(altAttackDescription(name)));
         return 1;
      }
   }

   private static int setAltAutoAttackInterval(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if (!AltManager.isAlt(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("没有这个小号: " + name));
         return 0;
      } else {
         int ms = IntegerArgumentType.getInteger(ctx, "ms");
         AltSettings.setIntervalMs(name, ms);
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470(altAttackDescription(name)));
         return 1;
      }
   }

   private static int setAltAutoAttackMode(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if (!AltManager.isAlt(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("没有这个小号: " + name));
         return 0;
      } else {
         AltSettings.AttackMode mode = AltSettings.AttackMode.parse(StringArgumentType.getString(ctx, "mode"));
         AltSettings.setMode(name, mode);
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470(altAttackDescription(name)));
         return 1;
      }
   }

   private static int setAltPassword(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if (!AltManager.isAlt(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("没有这个小号: " + name));
         return 0;
      } else {
         String password = StringArgumentType.getString(ctx, "password").trim();
         if (password.equalsIgnoreCase("off") || password.equalsIgnoreCase("clear")) {
            AltSettings.setPassword(name, "");
            ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已清除小号 " + name + " 的登录密码"));
            return 1;
         } else if (password.isEmpty()) {
            ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("密码不能为空（用 off 清除）"));
            return 0;
         } else {
            AltSettings.setPassword(name, password);
            ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已保存小号 " + name + " 的登录密码（进服遇到登录对话框会自动填写并登录）"));
            return 1;
         }
      }
   }

   private static boolean requireTakeover(CommandContext<FabricClientCommandSource> ctx) {
      if (AltTakeoverManager.isActive()) {
         return true;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("当前没有接管小号（主号就是当前玩家）"));
         return false;
      }
   }

   private static int mainCommand(CommandContext<FabricClientCommandSource> ctx) {
      if (!requireTakeover(ctx)) {
         return 0;
      } else {
         String command = StringArgumentType.getString(ctx, "command");
         if (!AltTakeoverManager.sendMainCommand(command)) {
            ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("主号后台连接不可用"));
            return 0;
         } else {
            String shown = command.startsWith("/") ? command : "/" + command;
            ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已用主号发送: " + shown));
            return 1;
         }
      }
   }

   private static int mainChat(CommandContext<FabricClientCommandSource> ctx) {
      if (!requireTakeover(ctx)) {
         return 0;
      } else {
         String message = StringArgumentType.getString(ctx, "message");
         if (!AltTakeoverManager.sendMainChat(message)) {
            ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("主号后台连接不可用"));
            return 0;
         } else {
            ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已用主号发送聊天: " + message));
            return 1;
         }
      }
   }

   private static int mainUse(CommandContext<FabricClientCommandSource> ctx) {
      if (!requireTakeover(ctx)) {
         return 0;
      } else if (!AltTakeoverManager.mainUseItem()) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("主号后台世界不可用"));
         return 0;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("主号已使用手中物品"));
         return 1;
      }
   }

   private static int mainAttack(CommandContext<FabricClientCommandSource> ctx) {
      if (!requireTakeover(ctx)) {
         return 0;
      } else if (!AltTakeoverManager.mainAttack()) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("主号 3 格内没有可攻击的敌对生物"));
         return 0;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("主号已攻击最近的敌对生物"));
         return 1;
      }
   }

   private static int listAlts(CommandContext<FabricClientCommandSource> ctx) {
      List<String> names = AltManager.getNames();
      if (names.isEmpty()) {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("还没有小号，使用 /sptest alt add <名字> 添加"));
         return 1;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("小号列表 (" + names.size() + "):"));

         for (String name : names) {
            AltSession session = AltManager.getSession(name);
            String state;
            if (session == null) {
               state = "未连接";
            } else {
               state = session.getState().getLabel();
               String detail = session.getDetail();
               if (detail != null && !detail.isEmpty()) {
                  if (detail.length() > 30) {
                     detail = detail.substring(0, 30) + "...";
                  }

                  state = state + " (" + detail + ")";
               }
            }

            ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470(" - " + name + ": " + state));
         }

         return 1;
      }
   }

   private static int viewTarget(CommandContext<FabricClientCommandSource> ctx) {
      String name = StringArgumentType.getString(ctx, "name");
      if ("self".equalsIgnoreCase(name)) {
         ViewManager.setSelf();
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("已回到自己视角"));
         return 1;
      } else if (AltTakeoverManager.isActive()) {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("接管小号时不能使用观察视角，请先返回主玩家"));
         return 0;
      } else if (ViewManager.setTargetByName(name)) {
         ((FabricClientCommandSource)ctx.getSource()).sendFeedback(class_2561.method_43470("视角已切换到: " + ViewManager.getModeLabel() + "（/sptest view self 返回）"));
         return 1;
      } else {
         ((FabricClientCommandSource)ctx.getSource()).sendError(class_2561.method_43470("无法切换视角：找不到玩家 " + name + "（或目标未在当前世界加载）"));
         return 0;
      }
   }
}
