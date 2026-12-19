package com.example.sptest.client.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Standalone local-run fixtures: only fake skills, model requests, and client ticks. */
public final class AiLocalRunRegression {
    private static final String OWNER = "TestOwner";
    private static final UUID OWNER_ID = new UUID(0, 1);
    private static final UUID OTHER_ID = new UUID(0, 2);
    private static final String OVERWORLD = "minecraft:overworld";
    private static final String EXPLORE_NEARBY = "探索附近";
    private static final String HUNT_ZOMBIE = "击杀一只僵尸";
    private static final String GOTO_THEN_WAIT = "先走到 (12, 64, -7)，然后等 3 刻";
    private static final AiMemory.Position START = new AiMemory.Position(0, 64, 0);
    private static final AiAction EXPLORE = action("explore", "{}");
    private static final AiAction GOTO = action("goto", "{\"x\":12,\"y\":64,\"z\":-7}");
    private static final AiAction WAIT = action("wait", "{\"ticks\":3}");

    public static void main(String[] args) {
        for (int count : List.of(1, 40, 100)) quantifiedExplore(count);
        explorationStopsOnUnverifiedViewpoint();
        explorationNeedsLocalContext();
        streamLaunchesBeforeEnd();
        streamContinuesOnlyAfterFreshReview();
        streamStopAndReplacement();
        truncatedStreamNeverReplays();
        worldChangePreventsContinuation();
        orderedGotoThenWait();
        orderedGotoIsCheckedAtLaunch();
        orderedWaitCannotChangeDuration();
        // 已取消“搜索需要主人授权”的策略，相关测试停用
        // 已取消“搜索需要主人授权”的策略，相关测试停用
        // 已取消“搜索需要主人授权”的策略，相关测试停用
        // 已取消“搜索需要主人授权”的策略，相关测试停用
        System.out.println("AiLocalRunRegression passed");
    }

    private static void quantifiedExplore(int count) {
        var f = new Fixture();
        var original = f.game.exploreOrigin();
        f.ask("探索 " + count + " 个不同视点");
        Set<AiMemory.Position> visited = new HashSet<>();
        for (int i = 1; i <= count; i++) {
            check(f.game.starts.size() == i && f.game.active != null,
                    count + " viewpoints: launch exactly one new step after each verified outcome, step " + i);
            var current = f.game.active;
            check(current.name().equals("explore") && original.equals(current.exploreOrigin()),
                    "quantified exploration keeps the request's origin even as the player moves");
            check(current.exploreExclusions().equals(visited), "exclude exactly the previously verified viewpoints");
            check(f.game.speech.stream().noneMatch(s -> s.contains(count + "/" + count + " 个新视点")),
                    "progress reports must not claim completion before the last verified result");
            var reached = point(i);
            visited.add(reached);
            f.arrive(reached);
        }
        f.ticks(5);
        check(f.game.starts.size() == count && f.game.active == null, "stop at exactly " + count + " viewpoints");
        f.privateReply(count + "/" + count);
        f.noModel();
    }

    private static void explorationStopsOnUnverifiedViewpoint() {
        for (boolean duplicate : List.of(true, false)) {
            var f = new Fixture();
            f.ask("探索 3 个视点");
            var first = point(1);
            f.arrive(first);
            check(f.game.active != null && f.game.active.exploreExclusions().equals(Set.of(first)),
                    "second exploration excludes the first verified viewpoint");
            if (duplicate) f.arrive(first);
            else f.finish(new AiSkills.Outcome(false, "没有找到可安全步行到达的新站点。"));
            f.ticks(5);
            check(f.game.starts.size() == 2 && f.game.active == null,
                    duplicate ? "duplicate arrival stops without counting a new viewpoint" : "no safe route stops without retrying");
            f.privateReply("1/3");
            f.privateReply(duplicate ? "没有确认到达新的探索视点" : "没有找到可安全步行到达的新站点");
            f.noModel();
        }
    }

    private static void explorationNeedsLocalContext() {
        var f = new Fixture();
        f.game.context = null;
        f.ask("探索 1 个视点");
        f.ticks(3);
        check(f.game.starts.isEmpty(), "do not start local movement without a local context");
        f.privateReply("当前位置");
        f.noModel();
    }

    private static void streamLaunchesBeforeEnd() {
        var f = new Fixture();
        var origin = f.game.exploreOrigin();
        var stream = f.open(EXPLORE_NEARBY);
        check(f.game.starts.isEmpty() && f.decisions.isEmpty(), "opening the stream alone cannot launch a skill");
        var bogus = point(99);
        stream.add(new AiModel.BatchStart(3), new AiModel.BatchAction(1,
                EXPLORE.withExploreExclusions(List.of(bogus)).withExploreOrigin(new AiAction.ExploreOrigin(OVERWORLD, bogus))));
        f.ticks(1);
        f.starts("explore");
        check(f.game.verified.size() == 1 && f.game.speech.isEmpty() && f.decisions.isEmpty(),
                "first complete action is checked and launched before another action or End arrives");
        check(f.game.active.exploreExclusions().isEmpty() && f.game.active.exploreOrigin().equals(origin),
                "discard supplied exploration attributes and attach the local origin");

        stream.add(new AiModel.BatchRepeat(2, 2));
        f.ticks(2);
        check(stream.delivered == 3 && f.game.verified.size() == 1,
                "consume repeat while the skill is active, but defer checks until launch");
        f.starts("explore");
        var first = point(1);
        var second = point(2);
        f.arrive(first);
        f.starts("explore", "explore");
        check(f.game.active.exploreExclusions().equals(Set.of(first)) && f.game.active.exploreOrigin().equals(origin),
                "first repeated action uses the newly verified visit and original origin");
        f.arrive(second);
        f.starts("explore", "explore", "explore");
        check(f.game.verified.size() == 3 && f.game.active.exploreExclusions().equals(Set.of(first, second))
                && f.game.active.exploreOrigin().equals(origin), "each repeated action is checked and refreshed independently");
        f.arrive(point(3));
        check(f.decisions.isEmpty(), "do not verify the completed batch until End arrives");

        stream.add(new AiModel.BatchEnd(false));
        var review = f.verification(3);
        review.reply("{\"action\":null,\"done\":true,\"achieved\":\"已确认三个视点\"}");
        f.ticks(5);
        f.starts("explore", "explore", "explore");
        check(f.game.active == null && f.streams.size() == 1 && f.decisions.size() == 1,
                "normal End leads to exactly one read-only verification and no new actions");
    }

    private static void streamContinuesOnlyAfterFreshReview() {
        var f = new Fixture();
        f.cfg.maxGoalActions = 2;
        var first = f.open(EXPLORE_NEARBY);
        first.add(new AiModel.BatchStart(1), new AiModel.BatchAction(1, EXPLORE), new AiModel.BatchEnd(true));
        f.ticks(4);
        f.starts("explore");
        check(f.decisions.isEmpty() && f.streams.size() == 1, "the end hint cannot open another stream while movement is active");
        f.arrive(point(1));
        var review = f.verification(1);
        var observed = review.observation();
        check(observed.get("batchSuggestedContinuation").getAsBoolean() && observed.get("canContinueExplore").getAsBoolean()
                && observed.getAsJsonObject("world").get("x").getAsInt() == point(1).x(),
                "review observes the arrival and can request more exploration, but cannot act");
        check(f.streams.size() == 1 && f.game.active == null, "wait for the review even when End suggested continuation");
        review.reply("{\"action\":null,\"done\":true,\"continueExplore\":true}");
        f.ticks(1);
        check(f.streams.size() == 2, "positive fresh review opens one continuation stream");
        var second = f.streams.getLast();
        check(second.remaining == 1
                && second.observation.get("remainingActions").getAsInt() == 1
                && second.observation.getAsJsonObject("world").get("x").getAsInt() == point(1).x(),
                "new stream uses the latest position and the remaining budget");
        second.add(new AiModel.BatchStart(1), new AiModel.BatchAction(1, EXPLORE), new AiModel.BatchEnd(true));
        f.ticks(1);
        check(f.game.active.exploreExclusions().equals(Set.of(point(1))), "continuation cannot count the old viewpoint again");
        f.arrive(point(2));
        f.ticks(3);
        var last = f.decisions.getLast();
        check(f.decisions.size() == 2 && !last.observation().get("canContinueExplore").getAsBoolean(),
                "the total cap allows verification but no further movement");
        last.reply("{\"action\":null,\"done\":true,\"continueExplore\":true}");
        f.ticks(5);
        f.starts("explore", "explore");
        check(f.streams.size() == 2 && f.game.active == null, "do not open another stream at the cap");
        f.privateReply("我走到了 2 个新视点啦");
    }

    private static void streamStopAndReplacement() {
        for (boolean replace : List.of(false, true)) {
            var f = new Fixture();
            var stream = f.open(EXPLORE_NEARBY);
            stream.add(new AiModel.BatchStart(3), new AiModel.BatchRepeat(1, 2));
            f.ticks(1);
            f.starts("explore");
            int polls = stream.polls;
            f.ask(replace ? "探索 1 个视点" : "停下");
            check(stream.cancelled && f.game.interrupted == 1, "stop or new owner request cancels stream and active skill");
            stream.add(new AiModel.BatchAction(3, EXPLORE), new AiModel.BatchEnd(true));
            if (replace) {
                f.starts("explore", "explore");
                f.arrive(point(1));
                f.privateReply("1/1");
            }
            f.ticks(5);
            f.starts(replace ? new String[]{"explore", "explore"} : new String[]{"explore"});
            check(f.game.active == null && stream.polls == polls && f.streams.size() == 1 && f.decisions.isEmpty(),
                    "discard queued and late records from the stopped run");
        }
    }

    private static void truncatedStreamNeverReplays() {
        var f = new Fixture();
        var stream = f.open(EXPLORE_NEARBY);
        stream.add(new AiModel.BatchStart(3), new AiModel.BatchRepeat(1, 2));
        f.ticks(1);
        f.starts("explore");
        stream.add(new AiModel.BatchFailure("流式响应被截断"));
        f.arrive(point(1));
        f.starts("explore");
        check(stream.cancelled, "post-launch truncation cancels the transport and discards queued actions");
        var review = f.verification(1);
        review.reply("{\"action\":{\"name\":\"explore\",\"args\":{}},\"done\":true}");
        f.ticks(20);
        f.starts("explore");
        check(f.game.active == null && f.streams.size() == 1 && f.decisions.size() == 1,
                "a post-launch verifier cannot replay movement or turn into an executable fallback");
    }

    private static void worldChangePreventsContinuation() {
        var f = new Fixture();
        var stream = f.open(EXPLORE_NEARBY);
        stream.add(new AiModel.BatchStart(2), new AiModel.BatchRepeat(1, 2));
        f.ticks(1);
        f.starts("explore");
        f.game.context = new AiAgent.LocalContext(new Object(), OVERWORLD, 0);
        int polls = stream.polls;
        stream.add(new AiModel.BatchEnd(true));
        f.ticks(5);
        f.starts("explore");
        check(stream.cancelled && stream.polls == polls && f.game.interrupted == 1,
                "world identity change in the same dimension cancels the active run before consuming End");
        check(f.streams.size() == 1 && f.decisions.isEmpty() && f.game.active == null,
                "world change allows neither queued movement, read-only verification, nor streamed replan");
    }

    private static void orderedGotoThenWait() {
        var f = new Fixture();
        var stream = f.open(GOTO_THEN_WAIT);
        var origin = f.game.exploreOrigin();
        stream.add(new AiModel.BatchStart(2), new AiModel.BatchAction(1, GOTO), new AiModel.BatchAction(2, WAIT));
        f.ticks(2);
        f.starts("goto");
        check(f.game.verified.equals(List.of(GOTO)) && origin.equals(f.game.active.exploreOrigin()),
                "verify the requested coordinates and attach the local origin to goto");
        f.finish(new AiSkills.Outcome(true, "已到达指定坐标。"));
        f.starts("goto", "wait");
        check(f.game.verified.equals(List.of(GOTO, WAIT)) && f.game.active.integer("ticks") == 3,
                "verify and launch exactly the queued wait only after goto succeeds");
        stream.add(new AiModel.BatchEnd(false));
        f.finish(new AiSkills.Outcome(true, "已等候三刻。"));
        f.ticks(5);
        f.starts("goto", "wait");
        check(f.game.active == null && f.streams.size() == 1 && f.decisions.isEmpty(),
                "ordered batch finishes from verified skill outcomes without a legacy model request");
        f.privateReply("2/2");
    }

    private static void orderedGotoIsCheckedAtLaunch() {
        var f = new Fixture();
        var stream = f.open(GOTO_THEN_WAIT);
        f.game.safe = false;
        stream.add(new AiModel.BatchStart(2), new AiModel.BatchAction(1, GOTO), new AiModel.BatchAction(2, WAIT));
        f.ticks(5);
        check(f.game.verified.equals(List.of(GOTO)) && f.game.starts.isEmpty() && stream.cancelled,
                "locally unsafe goto never launches, and its dependent wait is discarded");
        f.assertNoExecutableFallback();
    }

    private static void orderedWaitCannotChangeDuration() {
        var f = new Fixture();
        var stream = f.open(GOTO_THEN_WAIT);
        stream.add(new AiModel.BatchStart(2), new AiModel.BatchAction(1, GOTO));
        f.ticks(1);
        f.starts("goto");
        stream.add(new AiModel.BatchAction(2, action("wait", "{\"ticks\":4}")));
        f.finish(new AiSkills.Outcome(true, "已到达指定坐标。"));
        f.assertNoExecutableFallback();
        f.starts("goto");
        check(stream.cancelled && f.game.active == null, "reject a wait that changes the requested three ticks");
    }

    private static void huntConsentAndRescans() {
        var f = huntOffer();
        f.chat("WrongOwner", OWNER_ID, true, "好");
        f.chat(OWNER, OTHER_ID, true, "好");
        f.chat(OWNER, OWNER_ID, false, "好");
        check(f.game.starts.isEmpty() && f.game.scans.equals(List.of(START)),
                "a different sender, wrong UUID, or unverified identity cannot authorize search");
        f.chat(OWNER, OWNER_ID, true, "好");
        f.starts("explore");
        check(f.game.scans.equals(List.of(START, START)), "exact authenticated yes triggers a fresh scan before moving");
        f.chat(OWNER, OWNER_ID, true, "好");
        f.starts("explore");
        var first = point(1);
        var second = point(2);
        f.arrive(first);
        f.starts("explore", "explore");
        check(f.game.scans.equals(List.of(START, START, first)), "rescan immediately after the first new viewpoint");
        check(f.game.active.exploreExclusions().equals(Set.of(first)), "exclude the first verified search viewpoint");
        var target = action("hunt", "{\"id\":42}").withExploreOrigin(f.game.originalOrigin);
        f.game.hostileResult = new AiAgent.HostileScan(true, new Object(), target);
        f.arrive(second);
        f.starts("explore", "explore", "hunt");
        check(f.game.scans.equals(List.of(START, START, first, second)) && f.game.active == target,
                "rescan again and launch the locally observed target instead of taking another viewpoint");
        f.finish(new AiSkills.Outcome(true, "已观察到狩猎目标（ID 42）死亡。"));
        f.ticks(5);
        f.starts("explore", "explore", "hunt");
        check(f.game.active == null && f.game.scans.size() == 4, "verified death completes the single-target request");
        f.privateReply("1/1 只僵尸倒下了，我搜了 2 个新视点");
        f.noModel();
    }

    private static void nearMatchDoesNotAuthorizeHunt() {
        var f = huntOffer();
        f.chat(OWNER, OWNER_ID, true, "好，我同意搜索");
        f.ticks(3);
        check(f.game.starts.isEmpty() && f.game.scans.equals(List.of(START)),
                "a sentence containing consent words is not an exact reply and cannot authorize search");
    }

    private static void huntConsentExpires() {
        var f = huntOffer();
        f.ticks(20 * 30 + 1);
        f.privateReply("超时");
        f.chat(OWNER, OWNER_ID, true, "好");
        f.ticks(5);
        check(f.game.starts.isEmpty() && f.game.scans.equals(List.of(START)) && f.streams.isEmpty(),
                "late yes cannot revive an expired search offer");
    }

    private static void stopInvalidatesHuntConsent() {
        var pending = huntOffer();
        pending.chat(OWNER, OWNER_ID, true, "停下");
        pending.chat(OWNER, OWNER_ID, true, "好");
        pending.ticks(5);
        check(pending.game.starts.isEmpty() && pending.game.scans.equals(List.of(START)),
                "stop discards an outstanding search offer before late yes can authorize it");

        var moving = huntOffer();
        moving.chat(OWNER, OWNER_ID, true, "好");
        moving.starts("explore");
        moving.chat(OWNER, OWNER_ID, true, "停下");
        moving.ticks(5);
        moving.starts("explore");
        check(moving.game.interrupted == 1 && moving.game.active == null && moving.game.scans.size() == 2,
                "stop interrupts an ongoing authorized search without another scan or movement");
        moving.noModel();
    }

    private static Fixture huntOffer() {
        var f = new Fixture();
        f.cfg.allowedPlayers.add("WrongOwner");
        f.chat(OWNER, OWNER_ID, true, HUNT_ZOMBIE);
        f.ticks(3);
        check(f.game.starts.contains("explore"), "no target: explore immediately without asking consent");
        check(f.game.speech.isEmpty(), "never asks the owner for search permission");
        f.noModel();
        f.noModel();
        return f;
    }

    private static AiMemory.Position point(int index) {
        return new AiMemory.Position(index, 64, 2);
    }

    private static AiAction action(String name, String args) {
        var json = new JsonObject();
        json.addProperty("name", name);
        json.add("args", JsonParser.parseString(args));
        return AiAction.parse(json);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record DecisionCall(JsonObject observation, CompletableFuture<AiModel.Decision> result) {
        void reply(String json) { result.complete(AiModel.decision(json)); }
    }

    private static final class Fixture {
        final AiConfig cfg = new AiConfig();
        final FakeRuntime game = new FakeRuntime();
        final List<DecisionCall> decisions = new ArrayList<>();
        final List<FakeStream> streams = new ArrayList<>();
        final AiAgent agent;

        Fixture() {
            cfg.enabled = true;
            cfg.autonomousGoals = true;
            cfg.apiKey = "offline-fixture";
            cfg.ownerName = OWNER;
            cfg.speechMode = "public"; // Local reports and offers must be private even in public mode.
            agent = new AiAgent(null, game, messages -> {
                var result = new CompletableFuture<AiModel.Decision>();
                decisions.add(new DecisionCall(observation(messages), result));
                return result;
            }, () -> cfg, term -> { throw new AssertionError("unexpected research: " + term); },
                    (messages, remaining) -> {
                        var stream = new FakeStream(observation(messages), remaining);
                        streams.add(stream);
                        return stream;
                    });
        }

        void ticks(int count) {
            for (int i = 0; i < count; i++) agent.tick();
        }

        void ask(String text) {
            check(agent.ask(text), "owner request accepted: " + text);
            ticks(1);
        }

        void chat(String sender, UUID id, boolean verified, String text) {
            agent.acceptChat(sender, text, true, verified, id);
            ticks(1);
        }

        FakeStream open(String text) {
            ask(text);
            check(streams.size() == 1 && decisions.isEmpty(), "open one batch stream for: " + text);
            return streams.getFirst();
        }

        void arrive(AiMemory.Position point) {
            game.position = point;
            finish(new AiSkills.Outcome(true, "已到达新视点；附近有橡树。", point));
        }

        void finish(AiSkills.Outcome result) {
            check(game.active != null && game.outcome == null, "only an active skill can produce an outcome");
            game.outcome = result;
            ticks(1);
            check(game.outcome == null, "the live skill outcome was consumed");
        }

        DecisionCall verification(int visits) {
            ticks(3);
            check(decisions.size() == 1, "exactly one ordinary model request for batch verification");
            var call = decisions.getFirst();
            var observed = call.observation();
            check(!observed.get("mayAct").getAsBoolean() && observed.get("localValidationOnly").getAsBoolean(),
                    "batch verification has no authority to act");
            check(observed.get("explorationVisits").getAsInt() == visits,
                    "verifier receives only completed, unique viewpoints");
            return call;
        }

        void assertNoExecutableFallback() {
            ticks(3);
            check(decisions.size() <= 1, "failed ordered batch cannot retry model decisions");
            if (!decisions.isEmpty()) {
                var decision = decisions.getFirst();
                check(!decision.observation().get("mayAct").getAsBoolean(), "ordered failure review must be read-only");
                decision.reply("{\"action\":{\"name\":\"explore\",\"args\":{}},\"done\":true}");
            }
            ticks(5);
            check(game.active == null && streams.size() == 1 && decisions.size() <= 1,
                    "failed ordered batch cannot execute a fallback or open another stream");
        }

        void starts(String... names) {
            var actual = game.starts.stream().map(AiAction::name).toList();
            check(actual.equals(List.of(names)), "expected skills " + List.of(names) + ", got " + actual);
        }

        void privateReply(String fragment) {
            var prefix = "/msg " + OWNER + " ";
            check(game.speech.stream().anyMatch(s -> s.startsWith(prefix) && s.contains(fragment)),
                    "expected private reply containing " + fragment + ", got " + game.speech);
            check(game.speech.stream().noneMatch(s -> !s.startsWith(prefix) && s.contains(fragment)),
                    "local result or consent prompt must not leak into public chat");
        }

        void noModel() {
            check(decisions.isEmpty() && streams.isEmpty() && agent.getCallCount() == 0,
                    "pure local run must not call either model transport");
        }

        private static JsonObject observation(JsonArray messages) {
            String content = messages.get(messages.size() - 1).getAsJsonObject().get("content").getAsString();
            return JsonParser.parseString(content.substring(content.indexOf('\n') + 1)).getAsJsonObject();
        }
    }

    private static final class FakeStream implements AiModel.BatchStream {
        final ArrayDeque<AiModel.BatchRecord> records = new ArrayDeque<>();
        final JsonObject observation;
        final int remaining;
        int polls;
        int delivered;
        boolean cancelled;

        FakeStream(JsonObject observation, int remaining) {
            this.observation = observation;
            this.remaining = remaining;
        }

        void add(AiModel.BatchRecord... records) { this.records.addAll(List.of(records)); }

        @Override public AiModel.BatchRecord poll() {
            polls++;
            var record = records.pollFirst();
            if (record != null) delivered++;
            return record;
        }

        @Override public void cancel() { cancelled = true; }
    }

    private static final class FakeRuntime implements AiAgent.Runtime {
        final List<AiAction> starts = new ArrayList<>();
        final List<AiAction> verified = new ArrayList<>();
        final List<String> speech = new ArrayList<>();
        final List<AiMemory.Position> scans = new ArrayList<>();
        final AiAction.ExploreOrigin originalOrigin = new AiAction.ExploreOrigin(OVERWORLD, START);
        AiAgent.LocalContext context = new AiAgent.LocalContext(new Object(), OVERWORLD, 0);
        AiMemory.Position position = START;
        AiAgent.HostileScan hostileResult = new AiAgent.HostileScan(true, null, null);
        AiAction active;
        AiSkills.Outcome outcome;
        int interrupted;
        boolean safe = true;

        @Override public boolean ready() { return true; }
        @Override public AiAgent.LocalContext localContext() { return context; }
        @Override public AiAction.ExploreOrigin exploreOrigin() { return new AiAction.ExploreOrigin(OVERWORLD, position); }
        @Override public JsonObject observe(String player) {
            var world = new JsonObject();
            world.addProperty("x", position.x());
            return world;
        }
        @Override public boolean say(String message) { speech.add(message); return true; }

        @Override public AiAgent.HostileScan hostile(String type, Set<Object> tried, AiAction.ExploreOrigin origin) {
            check("minecraft:zombie".equals(type) && originalOrigin.equals(origin),
                    "every hostile scan stays scoped to the requested zombie type and original position");
            scans.add(position);
            return hostileResult;
        }

        @Override public boolean verifyLocalStep(AiAction action) {
            verified.add(action);
            return safe;
        }

        @Override public void start(AiAction action, String owner) {
            check(active == null && OWNER.equals(owner), "launch one skill at a time for the owner");
            starts.add(action);
            active = action;
        }

        @Override public AiSkills.Outcome tick() {
            var result = outcome;
            if (result != null) active = null;
            outcome = null;
            return result;
        }

        @Override public void cancel() {
            if (active != null) interrupted++;
            active = null;
            outcome = null;
        }
    }
}
