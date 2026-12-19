package com.example.sptest.client.ai;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_9779;

/**
 * 左上角显示每个 AI 小号的当前任务、动作、待处理消息与最近反馈。
 */
public final class AiHud implements HudElement {

    private static final int X = 4;
    private static final int Y = 32;
    private static final int WIDTH = 230;
    private static final int LINE_H = 10;

    public static void register() {
        try {
            HudElementRegistry.addLast(class_2960.method_60655("sptest", "ai_hud"), new AiHud());
            System.out.println("[Sptest-AI] HUD 面板已注册");
        } catch (Throwable t) {
            System.err.println("[Sptest-AI] HUD 注册失败: " + t);
        }
    }

    @Override
    public void render(class_332 context, class_9779 tickCounter) {
        AiConfig cfg = AiConfig.get();
        if (!cfg.enabled || !cfg.hudVisible) {
            return;
        }
        List<AiAgent> agents = AiRouter.agents();
        if (agents.isEmpty()) {
            return;
        }
        class_310 mc = class_310.method_1551();
        if (mc.field_1772 == null || mc.field_1724 == null) {
            return;
        }

        List<String> lines = new ArrayList<>();
        for (AiAgent agent : agents) {
            String name = agent.getSession() == null ? "?" : agent.getSession().getName();
            lines.add("§b" + name + " §7[" + agent.getPhaseText() + "]");
            lines.add("§7目标: §f" + shorten(agent.getGoalText(), 34));
            lines.add("§7动作: §f" + agent.getActionText() + "  §7待处理消息 " + agent.getQueueSize());
            if (!agent.getLastSaid().isEmpty()) {
                lines.add("§7说: §f" + shorten(agent.getLastSaid(), 34));
            }
            if (!agent.getLastError().isEmpty()) {
                lines.add("§c错误: §f" + shorten(agent.getLastError(), 30));
            }
            lines.add("");
        }
        if (lines.isEmpty()) {
            return;
        }

        int height = 14 + lines.size() * LINE_H;
        context.method_25294(X, Y, X + WIDTH, Y + height, 0x99000000);
        context.method_25294(X, Y, X + 2, Y + height, 0xFF33CCFF);

        int ty = Y + 5;
        for (String line : lines) {
            if (!line.isEmpty()) {
                context.method_51433(mc.field_1772, line, X + 7, ty, 0xFFEEEEEE, true);
            }
            ty += LINE_H;
        }
    }

    private static String shorten(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.replace('\n', ' ').trim();
        return t.length() <= max ? t : t.substring(0, max - 1) + "…";
    }
}
