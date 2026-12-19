package com.example.sptest.client.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class AiRegression {
    private static final String OWNER = "Owner123";
    private static final String FOLLOW = """
            {"say":"Coming!","action":{"name":"follow","args":{"target":"Owner123"}},"done":true}
            """;
    private static final String WAIT = """
            {"action":{"name":"wait","args":{"ticks":3}},"done":false}
            """;
    private static final String CHAT = """
            {"say":"Here!","action":null,"done":true}
            """;
    private static final String OPEN = """
            {"action":{"name":"container_open","args":{"x":3,"y":64,"z":-7}},"done":true}
            """;
    private static final String MEMORY = """
            {"action":{"name":"container_memory","args":{}},"done":true}
            """;
    private static final String WAREHOUSE_OPEN = OPEN.replace("\"x\":3,\"y\":64,\"z\":-7", "\"warehouse\":\"仓库\"");
    private static final String REGISTER = OPEN.replace("container_open", "warehouse_register")
            .replace("\"z\":-7", "\"z\":-7,\"alias\":\"仓库\"");
    private static final String WITHDRAW = """
            {"action":{"name":"container_withdraw","args":{"x":3,"y":64,"z":-7,"item":"minecraft:beetroot_seeds","count":2}},"done":false}
            """;
    private static final String GIVE = WITHDRAW.replace("\"count\":2", "\"count\":2,\"give\":true").replace("false", "true");
    private static final String DEPOSIT = WITHDRAW.replace("container_withdraw", "container_deposit");
    private static final String GOTO = """
            {"action":{"name":"goto","args":{"x":8.5,"y":64,"z":-7.5}},"done":false}
            """;
    private static final String DROP = """
            {"action":{"name":"drop","args":{"item":"minecraft:beetroot_seeds","count":2}},"done":true}
            """;
    private static final String EXPLORE = """
            {"action":{"name":"explore","args":{}},"done":true}
            """;

    public static void main(String[] args) {
        decisionValidation();
        jsonModeOnlyOnOfficialEndpoint();
        officialProRequestUsesThinking();
        malformedFollowupDoesNotRepeatAction();
        scannerFindsNearestLandmarksInLoadedChunks();
        rayStopsAtUnloadedChunks();
        explicitBreakCannotUseTypeMining();
        unconfirmedDropStopsWithoutReplanning();
        containerSchemaValidation();
        containerMemoryCanAnswerWithoutAction();
        containerReadActionsReportConfirmedResults();
        failedContainerTransfersStopWithoutReplanning();
        confirmedDepositIsReported();
        ownerDeliveryUsesAuthenticatedSender();
        warehouseActionsRequireCurrentOwnerIntent();
        ownerMemoryUsesVerbatimAuthenticatedSource();
        ownerContextStaysOutOfGuestPrompts();
        expectedTravelCanBeStoppedWhileLoading();
        retrievalCanContinueWithNavigationAndExplicitDrop();
        retrievalCanContinueWithFollow();
        incompletePreparationIsReplanned();
        plannedStepCanStopAtConcreteBlocker();
        plannedWorkNeverSkipsOrRepeatsAStep();
        stopDiscardsPendingPlanStep();
        partialMiningNeverStartsNextStep();
        chatKeepsActiveFollow();
        aliasOnlyGetsLocalReply();
        stopIgnoresLateCompletion();
        failureReplansFromVerifiedResult();
        failureDoesNotRepeat();
        limitsSkillRounds();
        strangersCannotAct();
        twoAgentsAreIndependent();
        closeRejectsNewRequests();
        adaptiveGoalUsesFreshStateAfterTerminalSkill();
        explorationRequiresTwoDistinctVisits();
        repeatedExplorationPositionDoesNotCount();
        researchIsBoundedAndDeduplicated();
        stopDiscardsLateResearch();
        fullDepositAllowsOnlyOneAlternate();
        alternateDepositRejectsUnsafeChanges();
        diaryContextKeepsSpeechPrivateAndGuestsIsolated();
        simpleMiningUsesDirectSkillPath();
        System.out.println("AI regressions passed (43 scenarios)");
    }

    private static void decisionValidation() {
        assertThat(AiModel.decision(FOLLOW).action().name().equals("follow"), "valid follow");
        assertThat(AiAction.nativeCommand("@drophand all").integer("count") == 64, "native command shares validation");
        rejects(WAIT.replace("\"wait\"", "\"command\""));
        rejects(WAIT.replace("3", "3.5"));
        rejects(WAIT.replace("3", "\"3\""));
        rejects(WAIT.replace("3", "999"));
        rejects(WAIT.replace("3", "3,\"unknown\":1"));
        rejects(CHAT.replace("true", "false"));
        rejects("找到木桶啦");
        rejects("[" + CHAT + "]");
        rejects(CHAT + CHAT);
        rejects(CHAT.replace("\"done\"", "done"));
        rejects(CHAT.replace("null", "\"deposit\""));
        rejects(withPlan(GOTO, "goto", "到达坐标"));
        rejects(withPlan(GOTO, "wait", "等待", "goto", "到达坐标"));
        rejects(withPlan(FOLLOW, "follow", "跟随", "goto", "到达坐标"));
        rejects(withPlan(GOTO, "goto", "到达坐标", "warehouse_register", "登记仓库"));
        rejects(GOTO.replace("\"action\"", "\"blocker\":\"不通\",\"action\""));
        assertThat(AiModel.decision("```JSON\r\n" + CHAT + "```").say().equals("Here!"), "single fenced JSON accepted");
        try {
            AiModel.response("{\"choices\":[{\"finish_reason\":\"length\",\"message\":{\"content\":\"\"}}]}");
            throw new AssertionError("truncated response accepted");
        } catch (AiModel.Failure expected) {
            assertThat(expected.retryable, "truncation can be retried");
        }
    }

    private static void jsonModeOnlyOnOfficialEndpoint() {
        AiConfig cfg = new AiConfig();
        JsonArray messages = new JsonArray();
        var official = java.net.URI.create("https://api.deepseek.com/v1/chat/completions");
        var custom = java.net.URI.create("https://proxy.example.invalid/v1/chat/completions");
        assertThat(AiModel.requestBody(cfg, messages, "deepseek-chat", official).getAsJsonObject("response_format")
                .get("type").getAsString().equals("json_object"), "official requests enable JSON mode");
        assertThat(!AiModel.requestBody(cfg, messages, "deepseek-chat", custom).has("response_format"),
                "custom endpoint retains compatible request body");
    }

    private static void officialProRequestUsesThinking() {
        AiConfig cfg = new AiConfig();
        cfg.maxTokens = 1024;
        JsonArray messages = new JsonArray();
        messages.add(JsonParser.parseString("{\"role\":\"user\",\"content\":\"Look around\"}"));
        var official = java.net.URI.create("https://api.deepseek.com/v1/chat/completions");
        var proxy = java.net.URI.create("https://proxy.example.invalid/v1/chat/completions");
        var pro = AiModel.requestBody(cfg, messages, "deepseek-v4-pro", official);
        assertThat(pro.get("model").getAsString().equals("deepseek-v4-pro") && pro.get("messages").equals(messages)
                && pro.getAsJsonObject("response_format").get("type").getAsString().equals("json_object"),
                "official Pro preserves the model, messages and JSON mode");
        assertThat(pro.getAsJsonObject("thinking").get("type").getAsString().equals("enabled")
                && pro.get("reasoning_effort").getAsString().equals("low") && !pro.has("temperature")
                && pro.get("max_tokens").getAsInt() == 8192, "official Pro enables thinking with a larger token floor");
        cfg.maxTokens = 40_000;
        assertThat(AiModel.requestBody(cfg, messages, "deepseek-v4-pro", official).get("max_tokens").getAsInt() == 32_768,
                "official Pro caps output tokens");
        cfg.maxTokens = 1024;
        // 新策略：思考功能始终开启（不管官方还是代理），所以代理也应带 thinking
        var custom = AiModel.requestBody(cfg, messages, "deepseek-v4-pro", proxy);
        assertThat(custom.getAsJsonObject("thinking").get("type").getAsString().equals("enabled")
                && custom.get("max_tokens").getAsInt() == 8192,
                "thinking stays enabled on any endpoint");
    }

    private static void malformedFollowupDoesNotRepeatAction() {
        Fixture f = new Fixture();
        f.ask("Find the barrel and do something else", WAIT);
        f.game.outcome = new AiSkills.Outcome(true, "Reached barrel");
        f.agent.tick();
        f.requests.removeFirst().completeExceptionally(new AiModel.Failure("决策 JSON 语法不正确", true));
        f.agent.tick();
        for (int i = 0; i < 13; i++) f.agent.tick();
        assertThat(f.lastMessages.toString().contains("retryInstruction") && f.lastMessages.toString().contains("Reached barrel"),
                "retry carries both the format correction and the verified result");
        f.requests.removeFirst().completeExceptionally(new AiModel.Failure("模型返回空白", true));
        f.agent.tick();
        assertThat(f.game.starts.equals(List.of("wait")) && f.requests.isEmpty(), "malformed follow-up never replays a skill");
        assertThat(f.game.speech.getLast().contains("Reached barrel") && f.game.speech.getLast().contains("后续没能继续"),
                "fallback explains how far the task got");
    }

    private static void scannerFindsNearestLandmarksInLoadedChunks() {
        var barrel = AiScanner.kind("barrel", "minecraft:barrel", "木桶");
        var chest = AiScanner.kind("chest", "minecraft:chest", "箱子");
        var scan = AiScanner.survey(-1, 64, -1, (cx, cz) -> {
            if (cx != -1 || cz != -1) return null;
            return (x, y, z) -> {
                assertThat((x >> 4) == cx && (z >> 4) == cz, "blocks are read only from their loaded chunk");
                if (y == 64 && z == -1 && (x == -4 || x == -14)) return barrel;
                if (y == 68 && x == -1 && z == -1) return chest;
                return null;
            };
        });
        var hits = scan.getAsJsonArray("地标");
        assertThat(hits.size() == 2 && scan.get("范围内未加载区块数").getAsInt() > 0, "loaded landmarks and missing coverage reported");
        var nearest = hits.get(0).getAsJsonObject();
        assertThat(nearest.get("方块").getAsString().equals("minecraft:barrel"), "barrel distinct from chest");
        assertThat(nearest.getAsJsonArray("xyz").get(0).getAsInt() == -4 && nearest.get("方位").getAsString().equals("西"),
                "nearest barrel gets usable coordinates and direction");
        assertThat(hits.get(1).getAsJsonObject().get("高度差").getAsInt() == 4, "nearby containers on another floor are marked");
    }

    private static void rayStopsAtUnloadedChunks() {
        double corner = AiScanner.loadedRayLength(15.9, 15.8, 0.7, 0.7, 16, (cx, cz) -> cx != 1 || cz != 0);
        assertThat(corner > 0 && corner < 0.15, "ray notices even a short intersection with a missing chunk");
        double west = AiScanner.loadedRayLength(-15.5, -1, -1, 0, 16, (cx, cz) -> cx == -1 && cz == -1);
        assertThat(west > 0.49 && west < 0.5, "negative chunk boundary stops ray");
        assertThat(AiScanner.loadedRayLength(0, 0, 0, 0, 16, (cx, cz) -> true) == 16, "vertical ray in loaded chunk");
        assertThat(AiScanner.loadedRayLength(0, 0, 1, 0, 16, (cx, cz) -> false) == 0, "unloaded origin has no visible ray");
    }

    private static void explicitBreakCannotUseTypeMining() {
        String mine = """
                {"say":"挖圆石去啦","action":{"name":"mine","args":{"block":"cobblestone","count":1}},"done":true}
                """;
        String exact = """
                {"say":"只打这一块","action":{"name":"break_block","args":{"block":"cobblestone","x":3,"y":64,"z":7}},"done":true}
                """;
        rejects(exact.replace("\"x\":3", "\"x\":3.5"));
        Fixture pinned = new Fixture();
        pinned.ask("去挖了你面前的一个圆石", mine);
        assertThat(pinned.game.starts.isEmpty() && pinned.game.speech.isEmpty(), "specific target rejects category search before speech or movement");
        for (int i = 0; i < 13; i++) pinned.agent.tick();
        assertThat(pinned.lastMessages.toString().contains("break_block"), "retry teaches exact block skill");
        pinned.reply(exact);
        assertThat(pinned.game.starts.equals(List.of("break_block")), "exact action runs on retry");
        Fixture unspecified = new Fixture();
        unspecified.ask("随便挖一个圆石", mine);
        assertThat(unspecified.game.starts.equals(List.of("mine")), "generic request still mines by type");
        Fixture unsafeRetry = new Fixture();
        unsafeRetry.ask("打碎我旁边的圆石", mine);
        for (int i = 0; i < 13; i++) unsafeRetry.agent.tick();
        unsafeRetry.reply(mine);
        assertThat(unsafeRetry.game.starts.isEmpty() && unsafeRetry.game.speech.getLast().contains("坐标"),
                "persistent fallback asks for a coordinate, never searches");
    }

    private static void unconfirmedDropStopsWithoutReplanning() {
        Fixture f = new Fixture();
        f.ask("丢一个金苹果", """
                {"say":"我试试","action":{"name":"drop","args":{"item":"golden_apple","count":1}},"done":false}
                """);
        f.game.outcome = new AiSkills.Outcome(false, "等待服务器槽位更新超时，结果未知");
        f.agent.tick();
        assertThat(f.game.starts.equals(List.of("drop")) && f.requests.isEmpty(), "uncertain drop prevents a second planner attempt");
        assertThat(f.game.speech.getLast().contains("结果未知"), "player gets an honest uncertain outcome");
    }

    private static void containerSchemaValidation() {
        var open = AiModel.decision(OPEN).action();
        assertThat(open.name().equals("container_open") && open.integer("z") == -7, "exact block positions accepted");
        assertThat(AiModel.decision(MEMORY).action().name().equals("container_memory"), "memory action takes an empty object");
        var withdraw = AiModel.decision(WITHDRAW).action();
        assertThat(withdraw.integer("count") == 2 && !withdraw.flag("give") && withdraw.text("display").isEmpty(),
                "withdraw defaults to inventory and matches only registry ID");
        var named = AiModel.decision(DEPOSIT.replace("\"count\":2", "\"count\":2,\"display\":\"春日 甜菜种子\"")).action();
        assertThat(named.name().equals("container_deposit") && named.text("display").equals("春日 甜菜种子"),
                "exact visible stack name preserves spaces and Unicode");
        assertThat(AiModel.decision(GIVE).action().flag("give"), "give accepts a JSON boolean");
        assertThat(AiAction.docs().contains("give?:布尔值") && AiAction.docs().contains("display?:字符串"),
                "the schema documents optional argument types");
        rejects(OPEN.replace("\"x\":3", "\"x\":3.5"));
        rejects(OPEN.replace("\"x\":3", "\"x\":30000001"));
        rejects(MEMORY.replace("{}", "{\"x\":3}"));
        rejects(DEPOSIT.replace(",\"count\":2", ""));
        rejects(DEPOSIT.replace("\"count\":2", "\"count\":65"));
        rejects(DEPOSIT.replace("\"count\":2", "\"count\":2,\"give\":true"));
        rejects(WITHDRAW.replace("minecraft:beetroot_seeds", "all"));
        rejects(WITHDRAW.replace("\"count\":2", "\"count\":2,\"display\":\" \""));
        rejects(WITHDRAW.replace("\"count\":2", "\"count\":2,\"display\":\"A\\nB\""));
        rejects(GIVE.replace("\"give\":true", "\"give\":\"true\""));
        rejects(GIVE.replace("\"give\":true", "\"give\":true,\"recipient\":\"AnotherPlayer\""));
        assertThat(AiModel.decision(WAREHOUSE_OPEN).action().text("warehouse").equals("仓库"), "alias-only location accepted");
        assertThat(AiModel.decision(REGISTER).action().text("alias").equals("仓库"), "registration takes alias and coordinates");
        rejects(OPEN.replace("\"x\":3,", ""));
        rejects(OPEN.replace("\"z\":-7", "\"z\":-7,\"warehouse\":\"仓库\""));
        rejects(WAREHOUSE_OPEN.replace("\"warehouse\"", "\"x\":null,\"warehouse\""));
        rejects(WAREHOUSE_OPEN.replace("仓库", "/tpa Owner123"));
        rejects(REGISTER.replace(",\"alias\":\"仓库\"", ""));
        rejects(REGISTER.replace("\"x\":3,", ""));
        rejects(REGISTER.replace("\"alias\"", "\"home\""));
    }

    private static void containerMemoryCanAnswerWithoutAction() {
        Fixture f = new Fixture();
        f.ask("跟着我", FOLLOW);
        JsonArray memory = new JsonArray();
        memory.add(JsonParser.parseString("""
                {"方块":"minecraft:barrel","xyz":[3,64,-7],"最后确认":"2026-12-07T12:00:00Z","内容":[{"物品":"minecraft:beetroot_seeds","名称":"春日甜菜","数量":2}]}
                """));
        f.game.world.add("容器记忆", memory);
        f.ask("上次把春日甜菜放哪了？", """
                {"say":"上次确认在 (3,64,-7) 的木桶里。","action":null,"done":true}
                """);
        assertThat(f.observation().getAsJsonObject("world").getAsJsonArray("容器记忆").equals(memory),
                "fresh memory is passed through the observation");
        assertThat(f.game.starts.equals(List.of("follow")) && f.game.active && f.game.cancels == 0,
                "a memory answer does not reopen a container or interrupt follow");
    }

    private static void containerReadActionsReportConfirmedResults() {
        for (String action : List.of(OPEN, MEMORY)) {
            Fixture f = new Fixture();
            f.ask("看看容器", action);
            f.game.outcome = new AiSkills.Outcome(true, "木桶上次确认有 2 个甜菜种子。");
            f.agent.tick();
            assertThat(f.game.starts.equals(List.of(AiModel.decision(action).action().name()))
                    && f.game.speech.equals(List.of("木桶上次确认有 2 个甜菜种子。")) && f.requests.isEmpty(),
                    "terminal container read reports runner detail without replanning");
        }
    }

    private static void failedContainerTransfersStopWithoutReplanning() {
        for (String action : List.of(DEPOSIT, WITHDRAW, GIVE.replace("\"done\":true", "\"done\":false"))) {
            Fixture f = new Fixture();
            f.ask(AiModel.decision(action).action().flag("give")
                    ? "从木桶拿 2 个甜菜种子给我" : "在木桶存取 2 个甜菜种子", action);
            String detail = "只确认移动了 1 个甜菜种子，其余结果未知。";
            f.game.outcome = new AiSkills.Outcome(false, detail);
            for (int i = 0; i < 20; i++) f.agent.tick();
            assertThat(f.game.starts.equals(List.of(AiModel.decision(action).action().name()))
                    && f.agent.getCallCount() == 1 && f.requests.isEmpty() && f.agent.getPhaseText().equals("空闲"),
                    "failed transfer stops the whole job even when the model requested another round");
            assertThat(f.game.speech.equals(List.of(detail)) && f.agent.getLastError().contains(detail),
                    "player and status see the actual failed or partial result");
        }
    }

    private static void confirmedDepositIsReported() {
        Fixture f = new Fixture();
        f.ask("往这个木桶存 2 个甜菜种子", DEPOSIT.replace("false", "true"));
        String detail = "已确认存入 2 个甜菜种子。";
        f.game.outcome = new AiSkills.Outcome(true, detail);
        f.agent.tick();
        assertThat(f.game.speech.equals(List.of(detail)) && f.requests.isEmpty(),
                "terminal deposit reports confirmed count without a second model call");
    }

    private static void ownerDeliveryUsesAuthenticatedSender() {
        Fixture f = new Fixture();
        f.agent.acceptChat("owner123", "从木桶拿 2 个甜菜种子给我", true);
        f.agent.tick();
        assertThat(f.observation().get("mayGiveToOwner").getAsBoolean(), "authenticated owner can request delivery");
        f.reply(GIVE);
        assertThat(f.game.starts.equals(List.of("container_withdraw")) && "owner123".equals(f.game.startedOwner),
                "integrated delivery uses authenticated sender, not a model-supplied player");
        f.game.outcome = new AiSkills.Outcome(true, "已确认取出并丢给你 2 个甜菜种子。");
        f.agent.tick();
        assertThat(f.game.starts.size() == 1 && f.requests.isEmpty() && f.game.speech.size() == 1,
                "confirmed integrated delivery does not schedule a separate drop");

        Fixture guest = new Fixture();
        guest.cfg.allowedPlayers = List.of("Guest123");
        guest.agent.acceptChat("Guest123", "从木桶拿 2 个甜菜种子给我", true);
        guest.agent.tick();
        assertThat(guest.observation().get("mayAct").getAsBoolean() && !guest.observation().get("mayGiveToOwner").getAsBoolean(),
                "authorized guest can act but cannot request owner delivery");
        guest.reply(GIVE);
        assertThat(guest.game.starts.equals(List.of("container_withdraw")),
                "give is allowed without extra owner authorization");
        guest.agent.acceptChat("Guest123", "从木桶拿 2 个甜菜种子留背包", true);
        guest.agent.tick();
        guest.reply(WITHDRAW.replace("false", "true"));
        assertThat(guest.game.starts.equals(List.of("container_withdraw", "container_withdraw"))
                        && guest.game.startedOwner == null,
                "authorized guest may withdraw repeatedly and supplies no owner to the runner");
    }

    private static void warehouseActionsRequireCurrentOwnerIntent() {
        Fixture denied = new Fixture();
        denied.ask("从木桶取出 2 个甜菜种子留背包", GIVE);
        denied.ask("给我看看木桶里有什么", GIVE);
        denied.ask("拿出甜菜种子，不要给我", GIVE);
        denied.ask("告诉我怎么登记仓库", REGISTER);
        denied.ask("今天聊什么？", REGISTER);
        assertThat(denied.game.starts.isEmpty(), "owner name alone cannot authorize delivery or registration");

        Fixture registered = new Fixture();
        UUID ownerId = UUID.fromString("12345678-0000-4000-8000-000000000001");
        String request = "把这个箱子记作仓库，在旁边设个家点";
        registered.agent.acceptChat(OWNER, request, true, false, ownerId);
        registered.agent.tick();
        assertThat(registered.requests.isEmpty(), "a substituted owner name cannot register");
        registered.agent.acceptChat(OWNER, request, true, true, ownerId);
        registered.agent.tick();
        assertThat(registered.observation().get("mayRegisterWarehouse").getAsBoolean(), "owner registration intent shown to model");
        registered.reply(REGISTER.replace("true", "false").replace("\"action\"", "\"say\":\"马上设家\",\"action\""));
        assertThat(registered.game.starts.equals(List.of("warehouse_register")) && ownerId.equals(registered.game.startedOwnerId),
                "registration passes verified UUID to the skill");
        registered.game.outcome = new AiSkills.Outcome(true, "仓库已登记。");
        registered.agent.tick();
        assertThat(registered.requests.isEmpty() && registered.game.speech.isEmpty(),
                "successful registration stays silent and does not reschedule");
        Fixture natural = new Fixture();
        natural.ask("我允许了", REGISTER);
        assertThat(natural.game.starts.isEmpty(), "bare permission cannot revive an old registration");
        natural.ask("在这个木桶旁边设置一个家", REGISTER);
        assertThat(natural.game.starts.equals(List.of("warehouse_register")), "natural wording authorizes direct registration");

        Fixture lookup = new Fixture();
        lookup.game.world.add("已登记仓库", JsonParser.parseString("""
                [{"别名":"仓库","维度":"minecraft:the_nether"},{"别名":"药柜","维度":"minecraft:overworld"}]
                """));
        lookup.ask("打开药柜", WAREHOUSE_OPEN);
        lookup.ask("打开仓库", OPEN);
        assertThat(lookup.game.starts.isEmpty(), "a registered alias cannot be swapped for another alias or raw coordinates");
        lookup.ask("打开药柜", WAREHOUSE_OPEN.replace("仓库", "药柜"));
        assertThat(lookup.game.starts.equals(List.of("container_open")), "explicit observed alias can use integrated navigation");
    }

    private static void ownerMemoryUsesVerbatimAuthenticatedSource() {
        String fact = "我通常把圆石放在北塔";
        String candidate = CHAT.replace("\"done\":true", "\"done\":true,\"memoryCandidate\":\"" + fact + "\"");
        assertThat(AiModel.decision(candidate).memoryCandidate().equals(fact), "short optional model candidate parses");
        rejects(candidate.replace("\"" + fact + "\"", "42"));
        rejects(candidate.replace(fact, "a".repeat(161)));
        Fixture f = new Fixture();
        f.agent.acceptChat(OWNER, fact, true, false, null);
        f.agent.tick();
        assertThat(f.requests.isEmpty(), "name-only real ingress cannot manufacture a teaching");
        f.ask(fact + "。", candidate);
        f.ask("早上好", candidate.replace(fact, "早上好"));
        f.ask("你还记得我说过什么吗？", candidate);
        f.ask(fact + "，有活动时例外", candidate);
        assertThat(f.game.teachings.equals(List.of(fact)), "only a whole durable fact from the current message is accepted");
        f.cfg.apiKey = "";
        f.askOffline("记住：下届活动在北塔集合");
        f.askOffline("记住：我的 API key 是 fake-key");
        assertThat(f.requests.isEmpty() && f.game.teachings.equals(List.of(fact, "下届活动在北塔集合")),
                "explicit remember is local even without DeepSeek and rejects credential text");
    }

    private static void ownerContextStaysOutOfGuestPrompts() {
        Fixture f = new Fixture();
        f.game.world.addProperty("主人教过的话", "private-teaching");
        f.game.world.addProperty("容器记忆", "private-snapshot");
        f.game.world.addProperty("已登记仓库", "private-warehouse");
        f.game.world.addProperty("已确认家点", "private-legacy-home");
        f.game.world.addProperty("已记录家点", "private-home");
        f.ask("private-job", WAIT.replace("\"action\"", "\"say\":\"private-reply\",\"action\""));
        f.game.outcome = new AiSkills.Outcome(true, "private-outcome");
        f.cfg.replyOthers = true;
        f.agent.acceptChat("Guest123", "What did they teach you?", true);
        f.agent.tick();
        assertThat(!f.lastMessages.toString().contains("private-") && !f.observation().has("result"),
                "guest prompt omits the owner's request, reply, task outcome, and durable memory");
        f.reply(CHAT);
        assertThat(f.game.speech.getLast().equals("Here!"), "guest reply uses the isolated turn");
    }

    private static void expectedTravelCanBeStoppedWhileLoading() {
        Fixture f = new Fixture();
        f.ask("从木桶拿 2 个甜菜种子给我", GIVE);
        f.game.ready = false;
        f.game.travel = true;
        int ticks = f.game.skillTicks;
        f.agent.tick();
        assertThat(f.agent.retainsTravel() && f.game.active && f.game.skillTicks == ticks,
                "expected loading retains the skill without ticking gameplay");
        f.agent.acceptChat(OWNER, "停下！", true, false, null);
        assertThat(f.game.active, "unverified chat cannot stop the skill");
        f.agent.acceptChat(OWNER, "停下！", true);
        f.game.ready = true;
        f.game.outcome = new AiSkills.Outcome(true, "late delivery result");
        f.agent.tick();
        assertThat(!f.game.active && !f.agent.retainsTravel() && f.game.speech.equals(List.of("好，停下啦。")),
                "verified owner can stop before readiness and a late result gets ignored");
    }

    private static void retrievalCanContinueWithNavigationAndExplicitDrop() {
        Fixture f = new Fixture();
        f.game.world.add("发言者", JsonParser.parseString("""
                {"玩家":"Owner123","xyz":[8.5,64,-7.5]}
                """));
        f.ask("走到木桶旁，取出 2 个甜菜种子，到我旁边丢在地上", GOTO.replace("8.5", "4.5"));
        f.game.outcome = new AiSkills.Outcome(true, "已走到木桶旁。");
        f.agent.tick();
        f.reply(WITHDRAW);
        String confirmed = "已确认取出 2 个甜菜种子。";
        f.game.outcome = new AiSkills.Outcome(true, confirmed);
        f.agent.tick();
        assertThat(f.observation().get("result").getAsString().contains(confirmed)
                && f.observation().getAsJsonObject("world").getAsJsonObject("发言者").has("xyz"),
                "retrieval feeds verified outcome and fresh owner coordinates to the planner");
        f.reply(GOTO);
        f.game.outcome = new AiSkills.Outcome(true, "已到达主人附近。");
        f.agent.tick();
        assertThat(f.observation().get("result").getAsString().contains("已到达主人附近")
                && f.observation().getAsJsonArray("confirmedTransfers").get(0).getAsString().contains(confirmed),
                "confirmed retrieval survives a later navigation result");
        f.reply(DROP);
        f.game.outcome = new AiSkills.Outcome(true, "已确认丢出 2 个甜菜种子。");
        f.agent.tick();
        assertThat(f.game.starts.equals(List.of("goto", "container_withdraw", "goto", "drop"))
                && f.agent.getCallCount() == 4 && f.requests.isEmpty(), "explicit retrieval, navigation and drop fit the round budget");
    }

    private static void retrievalCanContinueWithFollow() {
        Fixture f = new Fixture();
        f.ask("取出 2 个甜菜种子，然后跟着我", WITHDRAW);
        f.game.outcome = new AiSkills.Outcome(true, "已确认取出 2 个甜菜种子。");
        f.agent.tick();
        f.reply(FOLLOW);
        assertThat(f.game.starts.equals(List.of("container_withdraw", "follow")) && f.game.active && f.requests.isEmpty(),
                "follow can be the ongoing final action after confirmed retrieval");
    }

    private static void incompletePreparationIsReplanned() {
        Fixture f = new Fixture();
        String terminalWalk = GOTO.replace("false", "true");
        f.ask("先走到 8 64 -7，然后跟着我", terminalWalk);
        assertThat(f.game.starts.isEmpty(), "terminal preparation alone cannot stand for the entire ordered request");
        for (int i = 0; i < 13; i++) f.agent.tick();
        assertThat(f.observation().get("formatError").getAsString().contains("先后步骤"), "retry asks for the missing plan");
        f.reply(walkThenFollow());
        assertThat(f.game.starts.equals(List.of("goto")), "only the first skill launches from a plan");
        f.game.world.add("发言者", JsonParser.parseString("{\"xyz\":[9,64,-6]}"));
        f.game.outcome = new AiSkills.Outcome(true, "到达指定地点。");
        f.agent.tick();
        assertThat(f.observation().getAsJsonObject("currentStep").get("skill").getAsString().equals("follow")
                && f.observation().getAsJsonObject("world").getAsJsonObject("发言者").getAsJsonArray("xyz").get(0).getAsInt() == 9
                && f.observation().getAsJsonArray("progress").get(0).getAsJsonObject().get("success").getAsBoolean(),
                "fresh world and outcome advance the plan despite done=true");
        f.reply(FOLLOW);
        assertThat(f.game.starts.equals(List.of("goto", "follow")) && f.requests.isEmpty(), "continuous follow is the final skill");
    }

    private static void plannedStepCanStopAtConcreteBlocker() {
        Fixture f = new Fixture();
        f.game.world.add("发言者", JsonParser.parseString("{\"xyz\":[9,64,-6]}"));
        f.ask("先走到 8 64 -7，然后跟着我", walkThenFollow());
        f.game.world.remove("发言者");
        f.game.outcome = new AiSkills.Outcome(true, "到达指定地点。");
        f.agent.tick();
        assertThat(!f.observation().getAsJsonObject("world").has("发言者"), "follow-up sees a disappeared target");
        f.reply(CHAT);
        for (int i = 0; i < 13; i++) f.agent.tick();
        f.reply("{\"action\":null,\"done\":true,\"blocker\":\"这里看不到你，没法开始跟随。\"}");
        assertThat(f.game.starts.equals(List.of("goto")) && f.agent.getPhaseText().equals("空闲")
                && f.game.speech.getLast().contains("看不到你"), "unfinished plan ends only with an explicit blocker");
    }

    private static void plannedWorkNeverSkipsOrRepeatsAStep() {
        Fixture f = new Fixture();
        var planned = withPlan(WITHDRAW, "container_withdraw", "取出种子", "goto", "到主人旁边", "drop", "把种子丢在地上");
        f.ask("取出种子，然后到我旁边丢在地上", planned);
        f.game.outcome = new AiSkills.Outcome(true, "取出 2 个种子。");
        f.agent.tick();
        f.reply(DROP);
        assertThat(f.game.starts.equals(List.of("container_withdraw")), "a drop cannot skip the navigation step");
        for (int i = 0; i < 13; i++) f.agent.tick();
        f.reply(GOTO);
        f.game.outcome = new AiSkills.Outcome(true, "到达指定地点。");
        f.agent.tick();
        f.reply(DROP);
        f.game.outcome = new AiSkills.Outcome(true, "已确认丢出 2 个种子。");
        f.agent.tick();
        assertThat(f.game.starts.equals(List.of("container_withdraw", "goto", "drop")) && f.requests.isEmpty(),
                "the original stages finish once in order");

        Fixture replay = new Fixture();
        replay.ask("从木桶取出 2 个甜菜种子后再考虑下一步", WITHDRAW);
        replay.game.outcome = new AiSkills.Outcome(true, "取出 2 个种子。");
        replay.agent.tick();
        replay.reply(WITHDRAW.replace("minecraft:beetroot_seeds", "beetroot_seeds"));
        assertThat(replay.game.starts.equals(List.of("container_withdraw")), "an equivalent completed transfer is not replayed");
    }

    private static void stopDiscardsPendingPlanStep() {
        Fixture f = new Fixture();
        f.ask("先走到 8 64 -7，然后跟着我", walkThenFollow());
        f.game.outcome = new AiSkills.Outcome(true, "到达指定地点。");
        f.agent.tick();
        var late = f.requests.removeFirst();
        f.agent.ask("停下");
        late.complete(AiModel.decision(FOLLOW));
        f.agent.tick();
        assertThat(f.game.starts.equals(List.of("goto")) && f.agent.getPhaseText().equals("已停止"),
                "owner stop discards both pending response and remaining plan");
    }

    private static void partialMiningNeverStartsNextStep() {
        Fixture f = new Fixture();
        String mine = "{\"action\":{\"name\":\"mine\",\"args\":{\"block\":\"cobblestone\",\"count\":2}},\"done\":false}";
        f.ask("先挖两个圆石，然后丢在地上", withPlan(mine, "mine", "挖两个圆石", "drop", "丢出两个圆石"));
        f.game.outcome = new AiSkills.Outcome(false, "只采到 1 个圆石。");
        f.agent.tick();
        assertThat(f.game.starts.equals(List.of("mine")) && f.requests.isEmpty()
                && f.game.speech.getLast().contains("只采到"), "partial mining cannot trigger a drop or retry");
    }

    private static String walkThenFollow() {
        return withPlan(GOTO.replace("false", "true"), "goto", "到指定坐标", "follow", "跟随主人");
    }

    private static String withPlan(String decision, String... skillAndGoal) {
        var steps = new JsonArray();
        for (int i = 0; i < skillAndGoal.length; i += 2) {
            var step = new JsonObject();
            step.addProperty("skill", skillAndGoal[i]);
            step.addProperty("goal", skillAndGoal[i + 1]);
            steps.add(step);
        }
        var obj = JsonParser.parseString(decision).getAsJsonObject();
        obj.add("plan", steps);
        return obj.toString();
    }

    private static void rejects(String json) {
        try {
            AiModel.decision(json);
            throw new AssertionError("invalid decision accepted: " + json);
        } catch (AiModel.Failure expected) {
            assertThat(expected.retryable, "invalid decisions can be corrected");
        }
    }

    private static void chatKeepsActiveFollow() {
        Fixture f = new Fixture();
        f.ask("Follow me", FOLLOW);
        int ticks = f.game.skillTicks;
        f.agent.ask("Are you there?");
        f.agent.tick();
        assertThat(f.game.skillTicks > ticks, "movement ticks while chat waits");
        f.reply(CHAT);
        assertThat(f.game.starts.equals(List.of("follow")), "no replacement skill for simple chat");
        assertThat(f.game.active && f.game.cancels == 0, "chat did not cancel follow");
        assertThat(f.game.speech.equals(List.of("Coming!", "Here!")), "chat returned once");
    }

    private static void aliasOnlyGetsLocalReply() {
        Fixture f = new Fixture();
        f.agent.acceptChat("Stranger123", "鲸鲸", true);
        assertThat(f.game.speech.isEmpty(), "unauthorized wake word is ignored");
        f.ask("Follow me", FOLLOW);
        int calls = f.agent.getCallCount();
        f.agent.acceptChat(OWNER, "鲸鲸", false);
        f.agent.tick();
        assertThat(f.game.speech.equals(List.of("Coming!", "在呢，怎么啦？")), "alias-only chat gets one reply");
        assertThat(f.game.active && f.agent.getCallCount() == calls, "wake word neither calls DeepSeek nor stops following");
        f.agent.acceptChat(OWNER, "鲸鲸看看周围", false);
        f.agent.tick();
        assertThat(f.agent.getCallCount() == calls + 1 && f.lastMessages.toString().contains("看看周围"),
                "alias followed by a question still reaches the model");
    }

    private static void stopIgnoresLateCompletion() {
        Fixture f = new Fixture();
        f.ask("Follow me", FOLLOW);
        f.agent.ask("Something else");
        f.agent.tick();
        var late = f.requests.removeFirst();
        f.agent.ask("停下！");
        late.complete(AiModel.decision(FOLLOW));
        f.agent.tick();
        assertThat(f.game.starts.size() == 1 && !f.game.active, "stop released skill and dropped old response");
        assertThat(f.agent.getCallCount() == 2, "stop neither calls model nor restarts tasks");
        assertThat(f.game.speech.equals(List.of("Coming!", "好，停下啦。")), "no reply from old model result");
    }

    private static void failureReplansFromVerifiedResult() {
        Fixture f = new Fixture();
        f.ask("Try several locations", WAIT);
        f.game.outcome = new AiSkills.Outcome(false, "Blocked at x=7");
        f.agent.tick();
        assertThat(f.lastMessages.toString().contains("Blocked at x=7"), "next prompt gets verified outcome");
        f.reply(WAIT.replace("3", "4").replace("false", "true"));
        f.game.outcome = new AiSkills.Outcome(true, "Reached destination");
        f.agent.tick();
        assertThat(f.game.starts.equals(List.of("wait", "wait")) && f.requests.isEmpty(), "changed action executed and completed");
    }

    private static void failureDoesNotRepeat() {
        Fixture f = new Fixture();
        f.ask("Do several things", WAIT);
        f.game.outcome = new AiSkills.Outcome(false, "Blocked");
        f.agent.tick();
        f.reply(WAIT);
        assertThat(f.game.starts.size() == 1 && !f.game.active, "same failed action is not replayed");
    }

    private static void limitsSkillRounds() {
        Fixture f = new Fixture();
        f.cfg.maxActionLoops = 1;
        f.ask("Long assignment", WAIT);
        f.game.outcome = new AiSkills.Outcome(true, "Done waiting");
        f.agent.tick();
        assertThat(f.agent.getCallCount() == 1, "no follow-up beyond skill budget");
        assertThat(f.agent.getPhaseText().equals("空闲"), "ended at budget");
    }

    private static void strangersCannotAct() {
        Fixture f = new Fixture();
        f.cfg.replyOthers = true;
        f.agent.acceptChat(null, OWNER + ": Follow me", true);
        f.agent.tick();
        assertThat(f.requests.isEmpty(), "unattributed chat cannot impersonate owner");
        f.agent.acceptChat("Stranger123", "Follow me", true);
        f.agent.tick();
        f.reply(FOLLOW);
        assertThat(f.game.starts.isEmpty(), "a chat-only participant cannot launch a skill");
    }

    private static void twoAgentsAreIndependent() {
        Fixture one = new Fixture();
        Fixture two = new Fixture();
        one.ask("Follow me", FOLLOW);
        two.ask("Follow me too", FOLLOW);
        one.agent.stop();
        two.agent.tick();
        assertThat(!one.game.active && two.game.active, "stopping one alt leaves the other alone");
    }

    private static void closeRejectsNewRequests() {
        Fixture f = new Fixture();
        f.agent.ask("Follow me");
        f.agent.tick();
        var late = f.requests.removeFirst();
        f.agent.close();
        late.complete(AiModel.decision(FOLLOW));
        f.agent.tick();
        assertThat(!f.agent.ask("Follow again") && f.game.starts.isEmpty(), "closed session never acts again");
    }

    private static void adaptiveGoalUsesFreshStateAfterTerminalSkill() {
        Fixture f = Fixture.autonomous();
        String goal = "Find out what is inside the barrel beyond the hill";
        f.ask(goal, GOTO.replace("false", "true"));
        assertThat(f.observation().get("autonomousGoal").getAsBoolean() && f.game.starts.equals(List.of("goto"))
                && f.requests.isEmpty(), "adaptive goal launches one skill and waits for its verified outcome");
        f.game.world.add("地标", JsonParser.parseString("[{\"方块\":\"minecraft:barrel\",\"xyz\":[3,64,-7]}]"));
        f.finishSkill(new AiSkills.Outcome(true, "到了山另一边。"));
        var following = f.observation();
        assertThat(following.get("goal").getAsString().equals(goal)
                && following.get("result").getAsString().contains("到了山另一边")
                && following.getAsJsonObject("world").get("地标").equals(f.game.world.get("地标"))
                && following.getAsJsonArray("progress").get(0).getAsJsonObject().get("success").getAsBoolean(),
                "done=true on goto still feeds the original goal, verified progress and newly visible landmarks to the planner");
        f.reply(OPEN);
        f.finishSkill(new AiSkills.Outcome(true, "木桶里有 2 个甜菜种子。"));
        assertThat(f.game.starts.equals(List.of("goto", "container_open")) && f.game.speech.isEmpty()
                && f.observation().get("result").getAsString().contains("2 个甜菜种子"),
                "the next skill runs once and yields evidence before the overall goal is reported");
        f.reply(achieved("木桶里确认有 2 个甜菜种子。"));
        f.agent.tick();
        assertThat(f.agent.getCallCount() == 3 && f.requests.isEmpty() && f.agent.getPhaseText().equals("空闲")
                && f.game.speech.equals(List.of("木桶里确认有 2 个甜菜种子。")), "achieved closes the goal with one verified reply");
    }

    private static void explorationRequiresTwoDistinctVisits() {
        Fixture f = Fixture.autonomous();
        var first = new AiMemory.Position(4, 64, -7);
        var second = new AiMemory.Position(12, 64, -7);
        f.ask("探索至少 2 个视点并把发现按方位分类", EXPLORE);
        assertThat(f.observation().get("minimumExplorationVisits").getAsInt() == 2, "the requested visit minimum reaches the model");
        f.finishSkill(new AiSkills.Outcome(true, "到了第一个视点。", first, null));
        assertThat(f.observation().get("explorationVisits").getAsInt() == 1, "one confirmed position counts as one visit");
        f.reply(achieved("已经探索完了。"));
        assertThat(f.game.speech.isEmpty() && f.game.starts.equals(List.of("explore")), "early achieved does not end exploration");
        f.advanceRetry();
        assertThat(f.observation().get("formatError").getAsString().contains("没达到要求"), "early completion requests a correction");
        f.reply(EXPLORE);
        assertThat(f.game.actions.getLast().exploreExclusions().equals(Set.of(first)), "runner excludes the first verified viewpoint");
        f.finishSkill(new AiSkills.Outcome(true, "到了第二个视点。", second, null));
        assertThat(f.observation().get("explorationVisits").getAsInt() == 2, "a different verified viewpoint meets the minimum");
        f.reply(achieved("已确认到达两个不同视点。"));
        assertThat(f.game.starts.equals(List.of("explore", "explore")) && f.requests.isEmpty()
                && f.agent.getPhaseText().equals("空闲") && f.game.speech.equals(List.of("已确认到达两个不同视点。")),
                "exploration accepts achieved once two distinct visits are verified");
    }

    private static void repeatedExplorationPositionDoesNotCount() {
        Fixture f = Fixture.autonomous();
        var first = new AiMemory.Position(4, 64, -7);
        f.ask("探索至少 2 个视点并把发现按方位分类", EXPLORE);
        f.finishSkill(new AiSkills.Outcome(true, "到了第一个视点。", first, null));
        f.reply(EXPLORE);
        f.finishSkill(new AiSkills.Outcome(true, "回到了同一个视点。", first, null));
        assertThat(f.game.speech.equals(List.of("已确认到达 1/2 个新视点。没有确认到达新的探索视点。")) && f.requests.isEmpty(),
                "a skill claiming success at a previously reached position cannot count as a new visit");
    }

    private static void researchIsBoundedAndDeduplicated() {
        Fixture f = Fixture.autonomous();
        f.ask("Find a way to prepare for brewing", research("Brewing"));
        assertThat(f.researchTerms.equals(List.of("Brewing")) && f.requests.isEmpty() && f.game.starts.isEmpty(),
                "research uses the injected lookup and starts no skill");
        f.agent.tick();
        assertThat(f.requests.isEmpty(), "the planner waits for the outstanding lookup");
        f.finishResearch("Brewing excerpt");
        var first = f.observation().getAsJsonArray("wikiResults").get(0).getAsJsonObject();
        assertThat(first.get("term").getAsString().equals("Brewing") && first.get("excerpt").getAsString().equals("Brewing excerpt"),
                "the following decision sees the term and lookup result");

        f.reply(research("brewing"));
        f.advanceRetry();
        assertThat(f.researchTerms.equals(List.of("Brewing")) && f.observation().has("formatError")
                && f.observation().get("mayResearch").getAsBoolean(), "a case-equivalent repeat is rejected without spending a lookup");
        f.reply(research("Crafting"));
        f.finishResearch("Crafting excerpt");
        f.reply(research("Smelting"));
        f.finishResearch("Smelting excerpt");
        assertThat(!f.observation().get("mayResearch").getAsBoolean()
                && f.observation().getAsJsonArray("wikiResults").size() == 3 && f.observation().get("actionsTaken").getAsInt() == 0,
                "three results exhaust the research budget without consuming action rounds");
        f.reply(research("Trading"));
        f.advanceRetry();
        assertThat(f.researchTerms.equals(List.of("Brewing", "Crafting", "Smelting")) && f.observation().has("formatError"),
                "a fourth distinct lookup is rejected even if requested by the model");
        f.reply("{\"action\":null,\"done\":true,\"blocker\":\"这里没有酿造台。\"}");
        assertThat(f.game.starts.isEmpty() && f.requests.isEmpty() && f.agent.getPhaseText().equals("空闲")
                && f.game.speech.equals(List.of("这里没有酿造台。")), "a concrete blocker ends research cleanly");
    }

    private static void stopDiscardsLateResearch() {
        Fixture f = Fixture.autonomous();
        f.ask("Find a way to prepare for brewing", research("Brewing"));
        var late = f.lookups.removeFirst();
        assertThat(f.agent.ask("停下"), "owner can stop during research");
        assertThat(late.complete("late research excerpt"), "test transport delivers a result even after cancellation");
        f.agent.tick();
        assertThat(f.agent.getCallCount() == 1 && f.requests.isEmpty() && f.game.starts.isEmpty()
                && f.agent.getPhaseText().equals("已停止") && f.game.speech.equals(List.of("好，停下啦。")),
                "late research cannot resume a stopped goal");
        f.ask("Are you there?", CHAT);
        assertThat(!f.lastMessages.toString().contains("late research excerpt") && !f.observation().has("wikiResults"),
                "a later request cannot inherit the stopped lookup result");
    }

    private static final String DEPOSIT_WITH_FALLBACK = "存 2 个甜菜种子进箱子，如果箱子满了就找附近箱子放";
    private static final AiSkills.FullContainer FULL_CHEST = new AiSkills.FullContainer("minecraft:overworld",
            new AiMemory.Position(3, 64, -7), new AiMemory.Position(4, 64, -7));

    private static void fullDepositAllowsOnlyOneAlternate() {
        Fixture f = Fixture.autonomous();
        f.game.nearbyChest = new AiMemory.Position(6, 64, -7);
        f.ask(DEPOSIT_WITH_FALLBACK, DEPOSIT.replace("false", "true"));
        f.finishSkill(new AiSkills.Outcome(false, "箱子已满，确认存入 0 个。", null, FULL_CHEST));
        var feedback = f.observation();
        assertThat(feedback.get("canTryNearbyDeposit").getAsBoolean() && !feedback.get("mayResearch").getAsBoolean()
                && !feedback.has("confirmedTransfers")
                && feedback.getAsJsonObject("originalDeposit").equals(AiModel.decision(DEPOSIT).action().toJson()),
                "only a confirmed zero deposit opens a bounded alternate decision with the original transfer");
        f.reply(DEPOSIT.replace("\"x\":3", "\"x\":6").replace("false", "true"));
        assertThat(f.game.starts.equals(List.of("container_deposit", "container_deposit")) && f.game.checkedFullChest == FULL_CHEST
                && f.game.actions.getLast().integer("x") == 6 && f.game.actions.getLast().integer("count") == 2,
                "the distinct nearby container is validated against the full double chest and gets the same transfer");
        var alternateFull = new AiSkills.FullContainer("minecraft:overworld", f.game.nearbyChest, null);
        f.finishSkill(new AiSkills.Outcome(false, "备用箱也没有空位。", null, alternateFull));
        assertThat(f.requests.isEmpty() && f.agent.getCallCount() == 2 && f.agent.getPhaseText().equals("空闲")
                && f.game.speech.size() == 1 && f.game.speech.getFirst().contains("备用容器 (6, 64, -7)")
                && f.game.speech.getFirst().contains("备用箱也没有空位"), "even a confirmed full alternate cannot open a second fallback");
    }

    private static void alternateDepositRejectsUnsafeChanges() {
        for (String alternate : List.of(DEPOSIT.replace("\"x\":3", "\"x\":4"),
                DEPOSIT.replace("\"x\":3", "\"x\":6").replace("\"count\":2", "\"count\":1"))) {
            Fixture f = Fixture.autonomous();
            f.game.nearbyChest = new AiMemory.Position(6, 64, -7);
            f.ask(DEPOSIT_WITH_FALLBACK, DEPOSIT);
            f.finishSkill(new AiSkills.Outcome(false, "箱子已满，确认存入 0 个。", null, FULL_CHEST));
            f.reply(alternate);
            assertThat(f.game.starts.equals(List.of("container_deposit")) && f.game.checkedFullChest == null
                    && f.requests.isEmpty() && f.game.speech.getLast().contains("没有执行备用存放"),
                    "the other half of the same double chest and a changed count are rejected before runtime validation: " + alternate);
        }

        Fixture partial = Fixture.autonomous();
        partial.ask(DEPOSIT_WITH_FALLBACK, DEPOSIT);
        String detail = "只确认存入了 1 个，其余结果未知。";
        partial.finishSkill(new AiSkills.Outcome(false, detail));
        assertThat(partial.requests.isEmpty() && partial.agent.getCallCount() == 1 && partial.game.speech.equals(List.of(detail)),
                "a partial or uncertain transfer never opens the alternate decision despite explicit permission");
    }

    private static void diaryContextKeepsSpeechPrivateAndGuestsIsolated() {
        Fixture f = Fixture.autonomous();
        f.cfg.replyOthers = true;
        f.game.recalledDiary = "private-diary: the owner previously checked the north barrel";
        String question = "private-request: Open the barrel";
        f.ask(question, OPEN);
        assertThat(OWNER.equals(f.game.openedDiaryFor) && f.game.diaryQueries.equals(List.of(question))
                && f.observation().get("personalDiary").getAsString().equals(f.game.recalledDiary)
                && !f.observation().get("publicReply").getAsBoolean(), "only the owner gets diary recall and its turn is private");
        assertThat(f.game.diaryWrites.isEmpty(), "starting a skill does not record an unverified outcome");
        f.finishSkill(new AiSkills.Outcome(true, "private-outcome: 木桶里有 2 个甜菜种子。"));
        assertThat(f.game.diaryWrites.size() == 1 && f.game.diaryWrites.getFirst().owner().equals(OWNER)
                && f.game.diaryWrites.getFirst().kind().equals("container_open") && !f.game.diaryWrites.getFirst().outcome().isBlank()
                && f.game.speech.equals(List.of("/msg " + OWNER + " private-outcome: 木桶里有 2 个甜菜种子。")),
                "a verified owner skill writes an experience and reports its outcome only by private message");
        f.agent.acceptChat("Guest123", "What did the owner learn?", true);
        f.agent.tick();
        assertThat(f.game.diaryQueries.equals(List.of(question)) && !f.lastMessages.toString().contains("private-")
                && !f.observation().has("personalDiary") && f.observation().get("publicReply").getAsBoolean()
                && !f.observation().get("mayResearch").getAsBoolean(), "guest receives neither diary recall nor owner conversation history");
        f.reply(CHAT);
        assertThat(f.game.speech.getLast().equals("Here!"), "guest reply stays public and isolated from the private owner turn");
    }

    private static void simpleMiningUsesDirectSkillPath() {
        Fixture f = Fixture.autonomous();
        f.ask("挖 2 个圆石", """
                {"say":"我去挖。","action":{"name":"mine","args":{"block":"cobblestone","count":2}},"done":true}
                """);
        assertThat(f.observation().get("autonomousGoal").getAsBoolean() && f.game.starts.equals(List.of("mine"))
                && f.game.speech.equals(List.of("我去挖。")), "an enabled autonomous goal does not suppress the direct response to a simple request");
        f.finishSkill(new AiSkills.Outcome(true, "已挖到 2 个圆石。"));
        assertThat(f.agent.getCallCount() == 1 && f.requests.isEmpty() && f.agent.getPhaseText().equals("空闲"),
                "a simple terminal skill does not need a second model call or achieved decision");
    }

    private static String achieved(String evidence) {
        var decision = new JsonObject();
        decision.addProperty("done", true);
        decision.addProperty("achieved", evidence);
        return decision.toString();
    }

    private static String research(String term) {
        var decision = new JsonObject();
        decision.addProperty("done", false);
        decision.addProperty("research", term);
        return decision.toString();
    }

    private static void assertThat(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
    }

    private static final class Fixture {
        final AiConfig cfg = new AiConfig();
        final FakeGame game = new FakeGame();
        final ArrayDeque<CompletableFuture<AiModel.Decision>> requests = new ArrayDeque<>();
        final ArrayDeque<CompletableFuture<String>> lookups = new ArrayDeque<>();
        final List<String> researchTerms = new ArrayList<>();
        final AiAgent agent;
        JsonArray lastMessages;

        Fixture() {
            cfg.enabled = true;
            cfg.apiKey = "fake";
            cfg.ownerName = OWNER;
            cfg.speechMode = "public";
            cfg.autonomousGoals = false;
            agent = new AiAgent(null, game, messages -> {
                lastMessages = messages;
                var future = Fixture.<AiModel.Decision>lateCompletableFuture();
                requests.add(future);
                return future;
            }, () -> cfg, term -> {
                researchTerms.add(term);
                var future = Fixture.<String>lateCompletableFuture();
                lookups.add(future);
                return future;
            });
        }

        static Fixture autonomous() {
            Fixture f = new Fixture();
            f.cfg.autonomousGoals = true;
            return f;
        }

        private static <T> CompletableFuture<T> lateCompletableFuture() {
            // Simulates a transport whose result can arrive after cancellation.
            return new CompletableFuture<>() {
                @Override public boolean cancel(boolean mayInterrupt) { return false; }
            };
        }

        void finishSkill(AiSkills.Outcome result) {
            game.outcome = result;
            agent.tick();
        }

        void finishResearch(String result) {
            lookups.removeFirst().complete(result);
            agent.tick();
        }

        void advanceRetry() {
            for (int i = 0; i < 13; i++) agent.tick();
        }

        void ask(String question, String answer) {
            assertThat(agent.ask(question), "local request accepted");
            agent.tick();
            reply(answer);
        }

        void askOffline(String question) {
            assertThat(agent.ask(question), "local remember recognized");
            agent.tick();
        }

        void reply(String json) {
            requests.removeFirst().complete(AiModel.decision(json));
            agent.tick();
        }

        JsonObject observation() {
            String content = lastMessages.get(lastMessages.size() - 1).getAsJsonObject().get("content").getAsString();
            return JsonParser.parseString(content.substring(content.indexOf('\n') + 1)).getAsJsonObject();
        }
    }

    private record DiaryWrite(String owner, String kind, String outcome) {}

    private static final class FakeGame implements AiAgent.Runtime {
        final List<String> starts = new ArrayList<>();
        final List<AiAction> actions = new ArrayList<>();
        final List<String> speech = new ArrayList<>();
        final List<String> teachings = new ArrayList<>();
        final List<String> diaryQueries = new ArrayList<>();
        final List<DiaryWrite> diaryWrites = new ArrayList<>();
        final JsonObject world = new JsonObject();
        boolean ready = true;
        boolean active;
        boolean travel;
        int skillTicks;
        int cancels;
        String startedOwner;
        UUID startedOwnerId;
        String openedDiaryFor;
        String recalledDiary = "";
        AiMemory.Position nearbyChest;
        AiSkills.FullContainer checkedFullChest;
        AiSkills.Outcome outcome;

        FakeGame() { world.addProperty("inventory", "3 cobblestone"); }
        public boolean ready() { return ready; }
        public boolean retainTravel() { return travel; }
        public JsonObject observe(String player) { return world.deepCopy(); }
        public boolean teach(String owner, String text) { return teachings.add(text); }
        @Override public void openDiary(String owner) { openedDiaryFor = owner; }
        @Override public String recallDiary(String owner, String query) {
            diaryQueries.add(query);
            return recalledDiary;
        }
        @Override public void writeDiary(String owner, String kind, String outcome) {
            diaryWrites.add(new DiaryWrite(owner, kind, outcome));
        }
        @Override public boolean nearbyDepositTarget(AiAction action, AiSkills.FullContainer full) {
            checkedFullChest = full;
            return new AiMemory.Position(action.integer("x"), action.integer("y"), action.integer("z")).equals(nearbyChest);
        }
        public boolean say(String message) { speech.add(message); return true; }
        public void start(AiAction action, String owner) { start(action, owner, null); }
        public void start(AiAction action, String owner, UUID id) {
            starts.add(action.name());
            actions.add(action);
            startedOwner = owner;
            startedOwnerId = id;
            active = true;
        }
        public AiSkills.Outcome tick() {
            skillTicks++;
            var result = outcome;
            if (result != null) active = false;
            outcome = null;
            return result;
        }
        public void cancel() { active = false; cancels++; }
    }
}
