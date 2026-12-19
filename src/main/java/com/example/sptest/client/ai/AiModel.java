package com.example.sptest.client.ai;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

final class AiModel {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();

    private static final Gson STRICT_JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();

    static final int MAX_MEMORY_CANDIDATE = 160;
    static final int MAX_PLAN_STEPS = 12;
    static final int MAX_BATCH_ACTIONS = 100;

    record Step(String skill, String goal) {}
    record Decision(String say, AiAction action, boolean done, String memoryCandidate, List<Step> plan, String blocker,
                    String research, String achieved, boolean continueExplore) {}

    static final class Failure extends IllegalArgumentException {
        final boolean retryable;
        Failure(String message, boolean retryable) {
            super(message);
            this.retryable = retryable;
        }
    }

    @FunctionalInterface
    interface Request {
        CompletableFuture<Decision> send(JsonArray messages);
    }

    @FunctionalInterface
    interface BatchRequest {
        BatchStream open(JsonArray messages, int remaining);
    }

    interface BatchStream {
        BatchRecord poll();
        void cancel();
    }

    sealed interface BatchRecord permits BatchStart, BatchAction, BatchRepeat, BatchEnd, BatchFailure {}
    record BatchStart(int count) implements BatchRecord {}
    record BatchAction(int seq, AiAction action) implements BatchRecord {}
    record BatchRepeat(int seq, int count) implements BatchRecord {}
    record BatchEnd(boolean replan) implements BatchRecord {}
    record BatchFailure(String message) implements BatchRecord {}

    static CompletableFuture<Decision> request(AiConfig cfg, JsonArray messages) {
        HttpRequest request;
        try {
            URI endpoint = endpoint(cfg);
            String model = cfg.effectiveModel(endpoint);
            JsonObject body = requestBody(cfg, messages, model, endpoint);
            request = requestBuilder(cfg, endpoint, body)
                    .timeout(Duration.ofSeconds(officialPro(model, endpoint) ? 220 : 45))
                    .build();
        } catch (IllegalArgumentException ex) {
            return CompletableFuture.failedFuture(new Failure("DeepSeek 端点或配置无效", false));
        }
        var wire = HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        var result = wire.thenApply(r -> {
            int status = r.statusCode();
            if (status != 200) throw new Failure("DeepSeek HTTP " + status,
                    status == 408 || status == 429 || status >= 500);
            return response(r.body());
        });
        result.whenComplete((ignored, error) -> {
            if (result.isCancelled()) wire.cancel(true);
        });
        return result;
    }

    static boolean supportsBatch(AiConfig cfg) {
        try {
            return officialBatchEndpoint(endpoint(cfg));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    static BatchStream openBatch(AiConfig cfg, JsonArray messages, int remaining) {
        if (remaining < 1) return AiStream.rejected("没有剩余批处理动作额度");
        HttpRequest request;
        Duration total;
        boolean pro;
        try {
            URI endpoint = endpoint(cfg);
            if (!officialBatchEndpoint(endpoint)) return AiStream.rejected("批处理仅支持 DeepSeek 官方端点");
            String model = cfg.effectiveModel(endpoint);
            pro = officialPro(model, endpoint);
            total = Duration.ofSeconds(pro ? 220 : 45);
            JsonObject body = batchRequestBody(cfg, messages, model, endpoint);
            request = requestBuilder(cfg, endpoint, body).header("Accept", "text/event-stream").timeout(total).build();
        } catch (IllegalArgumentException ex) {
            return AiStream.rejected("DeepSeek 端点或配置无效");
        }
        var stream = new AiStream(Math.min(remaining, MAX_BATCH_ACTIONS), total, Duration.ofSeconds(30),
                Duration.ofSeconds(pro ? 90 : 40));
        try {
            stream.attach(HTTP.sendAsync(request, stream::response));
        } catch (RuntimeException ex) {
            stream.fail("DeepSeek 批处理连接失败");
        }
        return stream;
    }

    private static URI endpoint(AiConfig cfg) {
        if (cfg == null || cfg.baseUrl == null) throw new IllegalArgumentException();
        return URI.create(cfg.baseUrl.strip().replaceFirst("/+$", "") + "/chat/completions");
    }

    private static boolean officialBatchEndpoint(URI endpoint) {
        return AiConfig.isOfficial(endpoint) && Set.of("/chat/completions", "/v1/chat/completions").contains(endpoint.getRawPath());
    }

    private static HttpRequest.Builder requestBuilder(AiConfig cfg, URI endpoint, JsonObject body) {
        if (cfg.apiKey == null || cfg.apiKey.isBlank()) throw new IllegalArgumentException();
        return HttpRequest.newBuilder(endpoint)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + cfg.apiKey.strip())
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
    }

    static String batchPrompt(int remaining) {
        return """
                【本次批处理输出】覆盖此前所有回复格式要求。只输出纯文本 NDJSON（每行一个完整 JSON 对象，末尾换行），不要代码围栏、解释、聊天或额外字段。
                第一行 {"type":"start","count":N}：N 是本批展开后的动作总数，必须是 1 到 %d 之间的整数。
                接下来每行使用 {"type":"action","seq":K,"action":{"name":"wait","args":{"ticks":5}}}，其中 action 按技能定义填写，且仅允许 goto、look、wait、explore。
                多次探索可写成 {"type":"repeat","seq":K,"count":R}，只表示 R 次 explore（每次在游戏内重新观察并选未访问的站点）；R 是正整数。
                seq 从 1 开始按展开后的动作编号：普通动作后加 1，repeat 后加 R。最后一行是 {"type":"end","replan":false}。
                预计这些动作完成后仍需探索时，设置 replan=true 供验收参考；程序会根据执行结果和最新观察决定是否开下一批。只编排符合主人当前请求且有观察依据的动作；不确定、没有适用动作或必须使用其他技能时，只输出一行 {"type":"fallback"}，由普通决策处理。
                """.formatted(Math.clamp(remaining, 1, MAX_BATCH_ACTIONS));
    }

    static JsonObject batchRequestBody(AiConfig cfg, JsonArray messages, String model, URI endpoint) {
        if (!officialBatchEndpoint(endpoint)) throw new IllegalArgumentException();
        JsonObject body = requestBody(cfg, messages, model, endpoint);
        body.addProperty("stream", true);
        body.getAsJsonObject("response_format").addProperty("type", "text");
        return body;
    }

    static JsonObject requestBody(AiConfig cfg, JsonArray messages, String model, URI endpoint) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.add("messages", messages);
        boolean reasoner = model != null && model.toLowerCase(java.util.Locale.ROOT).contains("reasoner");
        if (cfg.thinkingEnabled || reasoner) {
            body.addProperty("max_tokens", Math.clamp(cfg.maxTokens, 8192, 32768));
            if (!reasoner) {
                // deepseek-chat 这类要靠参数打开思考；reasoner 本身就想，不能多传
                JsonObject thinking = new JsonObject();
                thinking.addProperty("type", "enabled");
                body.add("thinking", thinking);
                body.addProperty("reasoning_effort", "low");
            }
        } else {
            body.addProperty("max_tokens", Math.clamp(cfg.maxTokens, 256, 8192));
            if (!model.toLowerCase(java.util.Locale.ROOT).contains("reasoner")) {
                body.addProperty("temperature", Double.isFinite(cfg.temperature) ? Math.clamp(cfg.temperature, 0, 2) : 0.6);
            }
        }
        if (AiConfig.isOfficial(endpoint) && !reasoner) {
            JsonObject format = new JsonObject();
            format.addProperty("type", "json_object");
            body.add("response_format", format);
        }
        return body;
    }

    private static boolean officialPro(String model, URI endpoint) {
        return AiConfig.isOfficial(endpoint) && model.equals("deepseek-v4-pro");
    }

    static Decision response(String json) {
        try {
            JsonArray choices = JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("choices");
            JsonObject choice = choices.get(0).getAsJsonObject();
            JsonElement finish = choice.get("finish_reason");
            if (finish != null && !finish.isJsonNull() && finish.getAsString().equals("length")) {
                throw new Failure("回复被截断", true);
            }
            JsonElement content = choice.getAsJsonObject("message").get("content");
            if (content == null || content.isJsonNull()) throw new Failure("模型返回空白", true);
            return decision(AiAction.string(content, "最终回复"));
        } catch (Failure ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new Failure("DeepSeek 返回格式不正确", true);
        }
    }

    static Decision decision(String text) {
        if (text == null || text.isBlank()) throw new Failure("模型返回空白", true);
        String json = text.strip();
        if (json.startsWith("```") && json.endsWith("```")) {
            int newline = json.indexOf('\n');
            if (newline >= 3 && newline < json.length() - 3) {
                String language = json.substring(3, newline).strip();
                if (language.isEmpty() || language.equalsIgnoreCase("json")) {
                    json = json.substring(newline + 1, json.length() - 3).strip();
                }
            }
        }
        try {
            JsonElement parsed = STRICT_JSON.fromJson(json, JsonElement.class);
            if (parsed == null || !parsed.isJsonObject()) throw new Failure("决策必须是一条 JSON 对象", true);
            JsonObject obj = parsed.getAsJsonObject();
            if (!Set.of("say", "action", "done", "memoryCandidate", "plan", "blocker", "research", "achieved", "continueExplore")
                    .containsAll(obj.keySet())) {
                throw new IllegalArgumentException("决策带有未定义的字段");
            }
            String say = obj.has("say") ? AiAction.string(obj.get("say"), "say") : "";
            JsonElement doneValue = obj.get("done");
            if (doneValue == null || !doneValue.isJsonPrimitive() || !doneValue.getAsJsonPrimitive().isBoolean()) {
                throw new IllegalArgumentException("done 必须是布尔值");
            }
            JsonElement actionValue = obj.get("action");
            if (actionValue != null && !actionValue.isJsonNull() && !actionValue.isJsonObject()) {
                throw new IllegalArgumentException("action 必须是对象或 null");
            }
            AiAction action = actionValue == null || actionValue.isJsonNull() ? null : AiAction.parse(actionValue.getAsJsonObject());
            String research = shortField(obj, "research", 64);
            String achieved = shortField(obj, "achieved", 120);
            if (action == null && research.isEmpty() && !doneValue.getAsBoolean()) {
                throw new IllegalArgumentException("没有动作或查询时必须结束当前决策");
            }
            if (!research.isEmpty() && (action != null || doneValue.getAsBoolean() || !AiResearch.validQuery(research))) {
                throw new IllegalArgumentException("research 必须是一条公开的 Minecraft Wiki 英文搜索词，且不能同时执行技能");
            }
            JsonElement candidateValue = obj.get("memoryCandidate");
            String candidate = candidateValue == null || candidateValue.isJsonNull()
                    ? "" : AiAction.string(candidateValue, "memoryCandidate").strip();
            if (candidate.codePointCount(0, candidate.length()) > MAX_MEMORY_CANDIDATE
                    || candidate.matches("(?s).*[\\p{Cc}\\p{Zl}\\p{Zp}§].*")) {
                throw new IllegalArgumentException("memoryCandidate 必须是单行短文本");
            }
            List<Step> plan = readPlan(obj.get("plan"));
            if (!plan.isEmpty() && (action == null || !plan.getFirst().skill().equals(action.name()))) {
                throw new IllegalArgumentException("action 必须是计划的第一步");
            }
            String blocker = obj.has("blocker") ? AiAction.string(obj.get("blocker"), "blocker").strip() : "";
            if (obj.has("blocker") && (action != null || blocker.isEmpty() || blocker.length() > 120
                    || blocker.matches("(?s).*[\\p{Cc}\\p{Zl}\\p{Zp}§].*"))) {
                throw new IllegalArgumentException("blocker 仅用于无动作时说明具体阻碍");
            }
            if (!research.isEmpty() && !blocker.isEmpty()) {
                throw new IllegalArgumentException("查询和结束任务不能同时进行");
            }
            if (!achieved.isEmpty() && (action != null || !research.isEmpty() || !blocker.isEmpty())) {
                throw new IllegalArgumentException("achieved 仅用于报告已验证的目标结果");
            }
            boolean continueExplore = false;
            if (obj.has("continueExplore")) {
                var flag = obj.get("continueExplore");
                if (!flag.isJsonPrimitive() || !flag.getAsJsonPrimitive().isBoolean()) {
                    throw new IllegalArgumentException("continueExplore 必须是布尔值");
                }
                continueExplore = flag.getAsBoolean();
                if (continueExplore && (action != null || !research.isEmpty() || !blocker.isEmpty() || !achieved.isEmpty())) {
                    throw new IllegalArgumentException("继续探索只能作为无动作的验收结果");
                }
            }
            return new Decision(say, action, doneValue.getAsBoolean(), candidate, plan, blocker, research, achieved, continueExplore);
        } catch (Failure ex) {
            throw ex;
        } catch (JsonParseException ex) {
            throw new Failure("决策 JSON 语法不正确", true);
        } catch (IllegalArgumentException ex) {
            throw new Failure(ex.getMessage(), true);
        } catch (IllegalStateException ex) {
            throw new Failure("决策字段类型不正确", true);
        }
    }

    private static String shortField(JsonObject obj, String name, int limit) {
        if (!obj.has(name)) return "";
        String value = AiAction.string(obj.get(name), name).strip();
        if (value.codePointCount(0, value.length()) > limit || value.matches("(?s).*[\\p{Cc}\\p{Zl}\\p{Zp}§].*")) {
            throw new IllegalArgumentException(name + " 必须是一行短文本");
        }
        return value;
    }

    private static List<Step> readPlan(JsonElement value) {
        if (value == null) return List.of();
        if (!value.isJsonArray() || value.getAsJsonArray().size() < 2 || value.getAsJsonArray().size() > MAX_PLAN_STEPS) {
            throw new IllegalArgumentException("plan 必须是至少两步的简短列表，单步请省略 plan");
        }
        List<Step> steps = new ArrayList<>();
        for (JsonElement step : value.getAsJsonArray()) {
            if (!step.isJsonObject() || !step.getAsJsonObject().keySet().equals(Set.of("skill", "goal"))) {
                throw new IllegalArgumentException("每步只能包含 skill 和 goal");
            }
            JsonObject obj = step.getAsJsonObject();
            String skill = AiAction.string(obj.get("skill"), "skill");
            String goal = AiAction.string(obj.get("goal"), "goal").strip();
            if (!AiAction.known(skill) || skill.equals("stop") || skill.equals("warehouse_register")) {
                throw new IllegalArgumentException("计划须使用可依次执行的技能");
            }
            if (steps.stream().anyMatch(s -> s.skill().equals("follow"))) {
                throw new IllegalArgumentException("持续跟随只能是最后一步");
            }
            if (goal.isEmpty() || goal.codePointCount(0, goal.length()) > 80 || goal.matches("(?s).*[\\p{Cc}\\p{Zl}\\p{Zp}§].*")) {
                throw new IllegalArgumentException("goal 必须是一条简短的阶段目标");
            }
            steps.add(new Step(skill, goal));
        }
        return List.copyOf(steps);
    }
}
