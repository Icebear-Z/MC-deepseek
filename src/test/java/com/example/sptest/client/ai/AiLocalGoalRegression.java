package com.example.sptest.client.ai;

import java.util.List;

/** Offline fixtures for natural-language local routing, without starting the game or calling a model. */
public final class AiLocalGoalRegression {
    public static void main(String[] args) {
        explicitExploration();
        vanillaPve();
        orderedBatches();
        searchReplies();
        System.out.println("AiLocalGoalRegression passed");
    }

    private static void explicitExploration() {
        check(AiLocalGoal.explicitExploreCount("探索至少 2 个视点") == 2, "legacy viewpoint phrasing");
        check(AiLocalGoal.explicitExploreCount("探索40步") == 40, "each commanded exploration step is a new viewpoint");
        check(AiLocalGoal.explicitExploreCount("探索至少40步") == 40, "at least forty exploration steps");
        check(AiLocalGoal.explicitExploreCount("请帮我探索附近 ４０ 个新视点，然后告诉我你发现了什么。") == 40,
                "reporting findings does not introduce another action");
        check(AiLocalGoal.explicitExploreCount("探索二十一处新地点") == 21, "natural Chinese classifier and count");
        check(AiLocalGoal.explicitExploreCount("先去探索二十一个不同的观察点，完后总结一下探索结果。") == 21,
                "Chinese count and findings summary");
        check(AiLocalGoal.explicitExploreCount("Please explore 100 new waypoints, then say") == 0,
                "a vague follow-up is not a report of findings");
        check(AiLocalGoal.explicitExploreCount("Please explore 100 new viewpoints, then report what you found.") == 100,
                "English request at the limit");
        check(AiLocalGoal.explicitExploreCount("探索 101 个新视点") == 101, "keep explicitly oversized requests visible");
        check(AiLocalGoal.explicitExploreCount("探索一百零一步") == 101, "Chinese count above the limit");
        check(AiLocalGoal.explicitExploreCount("explore 999999999999999999 new waypoints") > 100, "overflow stays over limit");
        for (String text : List.of("探索", "探索0步", "探索两个箱子", "探索 2.5 个视点", "探索 2–4 个视点", "别探索2个视点",
                "探索2个视点吗", "可以帮我探索2个视点？", "探索2个视点？", "如果安全就探索2个视点", "‘探索2个视点’",
                "有人说探索2个视点", "先探索2个视点，再回到我这里", "探索2个视点，然后拿一块石头", "探索2个视点并告诉我怎样挖铁",
                "探索2个视点，汇报发现，再攻击僵尸", "explore 2 viewpoints then go back", "don't explore 2 viewpoints", "explore 2 waypoints\nthen wait")) {
            check(AiLocalGoal.explicitExploreCount(text) == 0, "not pure explicit exploration: " + text);
        }
        check(AiLocalGoal.explicitExploreCount(null) == 0, "null exploration input");
    }

    private static void vanillaPve() {
        var zombie = new AiLocalGoal.PvE("minecraft:zombie", "僵尸", 1, 40);
        check(zombie.equals(AiLocalGoal.parsePve("帮我击杀一只僵尸")), "default search and registry ID");
        check(zombie.equals(AiLocalGoal.parsePve("kill zombie")), "default target count without an explicit number");
        check(zombie.equals(AiLocalGoal.parsePve("Please slay a zombie.")), "explicit singular article");
        check(new AiLocalGoal.PvE("minecraft:zombie", "僵尸", 3, 40)
                .equals(AiLocalGoal.parsePve("击杀 3 只僵尸，找的话最多 40 步")), "explicit count and search budget");
        check(new AiLocalGoal.PvE("minecraft:zombie", "僵尸", 2, 40)
                .equals(AiLocalGoal.parsePve("kill 2 zombies")), "English plural");
        check(new AiLocalGoal.PvE("minecraft:wither_skeleton", "凋灵骷髅", 2, 100)
                .equals(AiLocalGoal.parsePve("kill 2 wither skeletons with up to 100 search steps")), "multiword exact alias and bounded budget");
        check(new AiLocalGoal.PvE("minecraft:zombie_villager", "僵尸村民", 2, 1)
                .equals(AiLocalGoal.parsePve("请击杀两只僵尸村民，最多搜索一步。")), "variant must not alias to a base type");
        check(new AiLocalGoal.PvE("minecraft:creeper", "苦力怕", 1, 40)
                .equals(AiLocalGoal.parsePve("kill minecraft:creeper")), "exact namespaced entity type");
        for (String text : List.of("杀怪", "攻击一只僵尸", "帮我击杀僵尸和骷髅", "打死一只附近的僵尸", "kill some zombies",
                "kill the zombie", "kill any mob", "kill zombie or skeleton", "kill 1 zombies, then pick up loot", "kill ZombieAlex",
                "击杀一个叫僵尸的玩家", "kill 1 minecraft:player", "kill a villager", "kill a wolf", "kill an enderman", "kill minecraft:wither",
                "kill a mod:zombie", "kill 0 zombies", "kill 101 zombies", "kill -1 zombie", "击杀僵尸，找的话最多 0 步",
                "击杀僵尸，找的话最多 101 步", "击杀僵尸，别搜索", "击杀僵尸，找到了告诉我", "不要击杀一只僵尸",
                "帮我击杀一只僵尸吗", "击杀一只僵尸？", "怎么击杀僵尸", "what if I kill a zombie", "‘kill a zombie’", "kill one zombie only if it attacks")) {
            check(AiLocalGoal.parsePve(text) == null, "leave nonmatching PvE request on the legacy path: " + text);
        }
        check(AiLocalGoal.parsePve(null) == null, "null hunt input");
    }

    private static void orderedBatches() {
        String route = "先走到坐标（１，６４，－２），然后朝北看，接着等待 20 刻，再去 3 65 +4。";
        check(AiLocalGoal.batchIntent(route), "explicit route with look and wait");
        check(AiLocalGoal.batchOrder(route).equals(List.of("goto", "look", "wait", "goto")), "actions in written order");
        check(AiLocalGoal.batchCoordinates(route).equals(List.of(new AiMemory.Position(1, 64, -2), new AiMemory.Position(3, 65, 4))),
                "use the two exact integer triples in written order");
        check(Double.valueOf(180).equals(AiLocalGoal.batchLookYaw(route, 1)) && AiLocalGoal.batchWaitTicks(route, 2) == 20,
                "retain explicit north yaw and wait duration by index");
        check(AiLocalGoal.batchLookYaw(route, 0) == null && AiLocalGoal.batchWaitTicks(route, 1) == 0,
                "typed metadata only applies to its own stage");
        String repeated = "First go to 10, 64, -5, then wait for 1 second, then go to 10, 64, -5.";
        check(AiLocalGoal.batchOrder(repeated).equals(List.of("goto", "wait", "goto")), "English sequence and decimal-free coordinates");
        check(AiLocalGoal.batchCoordinates(repeated).equals(List.of(new AiMemory.Position(10, 64, -5), new AiMemory.Position(10, 64, -5))),
                "even repeat destinations remain in the authored order");
        check(AiLocalGoal.batchOrder("先探索两步，然后看一下周围").equals(List.of("explore", "explore", "look")),
                "counted exploration expands when used as a stage");
        check(AiLocalGoal.batchOrder("先探索附近，然后等一秒").equals(List.of("explore", "wait")),
                "open-ended exploration as one stage of the sequence");
        String timed = "explore 2 steps, then wait for 5 seconds, then look east";
        check(AiLocalGoal.batchWaitTicks(timed, 2) == 100 && Double.valueOf(-90).equals(AiLocalGoal.batchLookYaw(timed, 3)),
                "convert seconds and retain typed metadata after counted stages");
        String implicit = "先向右看，再等一会儿";
        check(AiLocalGoal.batchIntent(implicit) && AiLocalGoal.batchWaitTicks(implicit, 1) == 0 && AiLocalGoal.batchLookYaw(implicit, 0) == null,
                "relative look and approximate wait have no absolute parameters");
        check(!AiLocalGoal.batchIntent("探索周围，回来告诉我发现了什么"), "returning is not merely reporting");
        check(AiLocalGoal.batchIntent("探索附近，然后汇报探索发现") && AiLocalGoal.batchOrder("探索附近，然后汇报探索发现").isEmpty(),
                "standalone open exploration has no fixed order");
        check(AiLocalGoal.batchOrder("explore 3 new viewpoints").equals(List.of("explore", "explore", "explore")),
                "standalone counted exploration has a fixed order");
        for (String text : List.of("先去 1 64 -2，然后丢种子", "goto 1 64 -2 then drop seeds", "先去 1 64 -2 再开箱", "去1 64 2，然后等待，顺便挖铁",
                "先等待，再攻击僵尸", "explore then report to Alice", "探索附近，如果看到僵尸就回来", "别探索附近", "explore nearby?",
                "先走到 1.5 64 0 然后等2秒", "先走到 ~1 64 ~ 然后等2秒", "先走到 1 64 然后等2秒", "走到 1 64 0 或 4 64 0 然后等2秒",
                "先走到 30000001 64 0 然后等2秒", "先走到 1 2049 0 然后等2秒", "先走到 999999999999 64 0 然后等2秒", "走到(1,64,-2 然后等2秒",
                "先往前走三步，然后等两秒", "先朝北看，再等10秒", "先不要看，然后等待20刻", "先去 1 64 2 再看周围？", "有人说先去1 64 2再抬头",
                "‘go to 1 64 2 then look around’", "今天想聊聊去哪里探索", "tell me where to go, then wait", "explore 101 steps")) {
            check(!AiLocalGoal.batchIntent(text) && AiLocalGoal.batchOrder(text).isEmpty() && AiLocalGoal.batchCoordinates(text).isEmpty(),
                    "no batch metadata for mixed or ambiguous requests: " + text);
        }
    }

    private static void searchReplies() {
        for (String text : List.of("是", "  同意搜索。  ", "继续搜索", "可以开始搜索", "YES!", "yes, please search")) {
            check(AiLocalGoal.confirmsSearch(text) && !AiLocalGoal.refusesSearch(text), "explicit confirmation: " + text);
        }
        for (String text : List.of("拒绝搜索", "不同意", "不要搜索！", "No.", "don't search", "no, don't search")) {
            check(AiLocalGoal.refusesSearch(text) && !AiLocalGoal.confirmsSearch(text), "explicit refusal: " + text);
        }
        for (String text : List.of("", "是吗", "确认搜索？", "‘同意搜索’", "yes?", "not sure", "yes but wait", "我说过同意搜索",
                "好的，等我一下", "不同意，但我下次考虑", "no then kill a zombie", "no, actually yes", "yes\nno")) {
            check(!AiLocalGoal.confirmsSearch(text) && !AiLocalGoal.refusesSearch(text), "not a complete reply: " + text);
        }
        check(!AiLocalGoal.confirmsSearch(null) && !AiLocalGoal.refusesSearch(null), "null consent input");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
