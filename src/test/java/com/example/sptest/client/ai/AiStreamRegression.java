package com.example.sptest.client.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;

public final class AiStreamRegression {
    private static final String START = "{\"type\":\"start\",\"count\":1}\n";
    private static final String WAIT = "{\"type\":\"action\",\"seq\":1,\"action\":{\"name\":\"wait\",\"args\":{\"ticks\":4}}}\n";
    private static final String END = "{\"type\":\"end\",\"replan\":false}\n";
    private static final String STOP = chunk(null, "stop", null);
    private static final String DONE = "data: [DONE]\n\n";
    private static final Duration LONG = Duration.ofSeconds(30);

    public static void main(String[] args) throws Exception {
        requestModes();
        incrementalRecordsAndEnd();
        terminalFailuresDiscardPending();
        invalidSchemas();
        fallbackAndLimits();
        cancellationAndDeadlines();
        System.out.println("AI stream regressions passed");
    }

    private static void requestModes() {
        var cfg = new AiConfig();
        var messages = new JsonArray();
        var official = URI.create("https://api.deepseek.com/v1/chat/completions");
        var model = cfg.effectiveModel(official);
        require(model.equals("deepseek-v4-pro"), "official aliases still select Pro");
        var ordinary = AiModel.requestBody(cfg, messages, model, official);
        require(ordinary.get("reasoning_effort").getAsString().equals("low") && !ordinary.has("stream")
                && ordinary.getAsJsonObject("thinking").get("type").getAsString().equals("enabled")
                && ordinary.getAsJsonObject("response_format").get("type").getAsString().equals("json_object"), "ordinary request");
        var stream = AiModel.batchRequestBody(cfg, messages, model, official);
        require(stream.get("reasoning_effort").getAsString().equals("low") && stream.get("stream").getAsBoolean()
                && stream.getAsJsonObject("thinking").get("type").getAsString().equals("enabled")
                && stream.getAsJsonObject("response_format").get("type").getAsString().equals("text"), "stream request");
        require(AiModel.supportsBatch(cfg), "official endpoint accepted");
        for (String endpoint : List.of("http://api.deepseek.com/v1", "https://api.deepseek.com.evil.invalid/v1",
                "https://alice@api.deepseek.com/v1", "https://api.deepseek.com:1234/v1", "https://api.deepseek.com/v1?x=",
                "https://api.deepseek.com/other", "https://api.deepseek.com/v1#x")) {
            cfg.baseUrl = endpoint;
            require(!AiModel.supportsBatch(cfg) && AiModel.openBatch(cfg, messages, 10).poll() instanceof AiModel.BatchFailure,
                    "nonofficial endpoint rejected before transport");
        }
    }

    private static void incrementalRecordsAndEnd() {
        var f = new Fixture(5);
        String start = START.replace(":1", ":4");
        f.bytes(("\uFEFF: 等待\r\n\r\n" + chunk(null, null, START + "不会公开")).getBytes(StandardCharsets.UTF_8), true);
        require(f.stream.poll() == null, "keepalive and reasoning ignored");
        String partial = start.substring(0, 8);
        f.feed(chunk(partial, null, null));
        require(f.stream.poll() == null, "partial NDJSON record is withheld");
        f.feed(chunk(start.substring(8), null, null));
        require(f.stream.poll().equals(new AiModel.BatchStart(4)), "start emitted incrementally");
        f.feed(chunk(WAIT + "{\"type\":\"repeat\",\"seq\":2,\"count\":2}\n", null, null));
        require(f.stream.poll() instanceof AiModel.BatchAction a && a.seq() == 1 && a.action().integer("ticks") == 4,
                "validated typed action emitted incrementally");
        require(f.stream.poll().equals(new AiModel.BatchRepeat(2, 2)), "compact explore repeat");
        String last = WAIT.replace("\"seq\":1", "\"seq\":4") + END.replace("false", "true").stripTrailing();
        f.bytes((chunk(last, null, null)).replace("\n", "\r\n").getBytes(StandardCharsets.UTF_8), true);
        require(f.stream.poll() instanceof AiModel.BatchAction a && a.seq() == 4 && f.stream.poll() == null,
                "sequence advances by expanded count, end held");
        f.feed(STOP);
        require(f.stream.poll() == null, "stop alone does not emit end");
        f.feed("data: [DONE]\n");
        require(f.stream.poll() == null, "terminator must be a complete SSE frame");
        f.feed("\n");
        require(f.stream.poll().equals(new AiModel.BatchEnd(true)) && f.stream.poll() == null && f.subscription.cancelled,
                "stop and DONE expose end once and stop reading");
    }

    private static void terminalFailuresDiscardPending() {
        for (String suffix : List.of(DONE, chunk(null, "length", null) + DONE,
                "data: {\"error\":\"secret\"}\n\n", STOP + DONE + "data: garbage\n\n")) {
            var f = new Fixture(1);
            f.feed(chunk(START + WAIT + END, null, null) + suffix);
            f.failure("invalid termination clears queued records");
        }
        var f = new Fixture(1);
        f.feed(chunk(START + WAIT + END, null, null) + STOP);
        f.body.onComplete();
        f.failure("EOF after stop but without DONE clears queue");
        f = new Fixture(1, LONG, LONG, LONG, 401, "text/event-stream");
        f.failure("HTTP failure cancels response without reading body");
        f = new Fixture(1, LONG, LONG, LONG, 200, "application/json");
        f.failure("wrong content type rejected");
    }

    private static void invalidSchemas() {
        for (String payload : List.of(START.replace(":1", ":0"), START.replace(":1", ":101"), START.replace(":1", ":2"),
                START.replace(":1", ":\"1\""), START.replace(":1", ":1.000000000000001"), START.replace(":1", ":1,\"count\":1"),
                WAIT, START + START, START + WAIT.replace("\"seq\":1", "\"seq\":2"), START + END, START + WAIT + WAIT,
                START + WAIT.replace("\"ticks\":4", "\"ticks\":0"), START + WAIT.replace("\"ticks\":4", "\"ticks\":4,\"debug\":true"),
                START + "{\"type\":\"repeat\",\"seq\":1,\"count\":2}\n", START + WAIT + END.replace("false", "\"false\""),
                START + WAIT + END + START, START + "{\"type\":\"repeat\",\"seq\":1,\"count\":1,\"name\":\"wait\"}\n",
                START + action("select", "{\"slot\":1}"), START + action("move", "{\"slot\":1,\"item\":\"stone\"}"),
                START + action("attack", "{\"id\":1}"), START + action("container_deposit", "{}"))) {
            var f = new Fixture(1);
            f.feed(chunk(payload, null, null) + STOP + DONE);
            f.failure("invalid NDJSON rejected");
        }
        for (String frame : List.of("event: message\ndata: {}\n\n", "data: {} trailing\n\n", "data: {\"choices\":[]}\n\n",
                "data: {\"choices\":[{\"index\":1,\"delta\":{}}]}\n\n", "data: {\"choices\":[{\"message\":{}}]}\n\n",
                "data: {\"choices\":[{\"delta\":{\"content\":true}}]}\n\n", "data: {\"choices\":[{\"delta\":{},\"delta\":{}}]}\n\n")) {
            var f = new Fixture(1);
            f.feed(frame);
            f.failure("malformed SSE event rejected");
        }
        var f = new Fixture(1);
        f.bytes(new byte[]{':', (byte) 0xC3, '\n', '\n'}, false);
        f.failure("malformed UTF-8 rejected");
    }

    private static void fallbackAndLimits() {
        var f = new Fixture(1);
        f.feed(chunk("{\"type\":\"fallback\"}\n", null, null) + STOP + DONE);
        f.failure("explicit fallback never proposes actions");
        f = new Fixture(AiModel.MAX_BATCH_ACTIONS);
        var batch = new StringBuilder(START.replace(":1", ":" + AiModel.MAX_BATCH_ACTIONS));
        for (int seq = 1; seq <= AiModel.MAX_BATCH_ACTIONS; seq++) {
            batch.append(WAIT.replace("\"seq\":1", "\"seq\":" + seq));
        }
        f.feed(chunk(batch.append(END).toString(), null, null) + STOP + DONE);
        require(f.stream.poll().equals(new AiModel.BatchStart(AiModel.MAX_BATCH_ACTIONS)), "maximum valid batch starts");
        for (int seq = 1; seq <= AiModel.MAX_BATCH_ACTIONS; seq++) {
            require(f.stream.poll() instanceof AiModel.BatchAction a && a.seq() == seq, "maximum batch fits the queue");
        }
        require(f.stream.poll().equals(new AiModel.BatchEnd(false)) && f.stream.poll() == null, "terminal record fits the queue");
        f = new Fixture(1);
        f.feed(":" + "a".repeat(AiStream.MAX_FRAME_BYTES));
        f.failure("bounded SSE frame");
        f = new Fixture(1);
        f.feed(chunk(" ".repeat(AiStream.MAX_RECORD_BYTES + 1), null, null));
        f.failure("bounded NDJSON record across deltas");
        f = new Fixture(1);
        String frame = ":" + "a".repeat(AiStream.MAX_FRAME_BYTES / 2) + "\n\n";
        for (int i = 0; i <= AiStream.MAX_WIRE_BYTES / frame.length(); i++) f.feed(frame);
        f.failure("bounded wire bytes including comments");
    }

    private static void cancellationAndDeadlines() throws InterruptedException {
        var f = new Fixture(1);
        var future = new CompletableFuture<Void>();
        f.stream.attach(future);
        f.feed(chunk(START + WAIT, null, null));
        f.stream.cancel();
        f.feed(chunk(END, null, null) + STOP + DONE);
        require(f.futureDone() && future.isCancelled() && f.subscription.cancelled && f.stream.poll() == null,
                "cancel clears queued records, future, and subscription and ignores late data");
        f = new Fixture(1);
        f.stream.cancel();
        future = new CompletableFuture<>();
        f.stream.attach(future);
        require(future.isCancelled(), "cancel before future attachment takes effect");
        deadline(Duration.ofMillis(50), LONG, LONG, false);
        deadline(LONG, Duration.ofMillis(50), LONG, true);
        deadline(LONG, LONG, Duration.ofMillis(50), false);
    }

    private static void deadline(Duration total, Duration idle, Duration first, boolean start) throws InterruptedException {
        var f = new Fixture(1, total, idle, first, 200, "text/event-stream");
        if (start) f.feed(chunk(START, null, null));
        long end = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (!f.futureDone() && System.nanoTime() < end) Thread.sleep(1);
        f.failure("deadline cancels even without polling or incoming bytes");
    }

    private static String action(String name, String args) {
        return "{\"type\":\"action\",\"seq\":1,\"action\":{\"name\":\"" + name + "\",\"args\":" + args + "}}\n";
    }

    private static String chunk(String text, String reason, String reasoning) {
        var delta = new JsonObject();
        if (text != null) delta.addProperty("content", text);
        if (reasoning != null) delta.addProperty("reasoning_content", reasoning);
        var choice = new JsonObject();
        choice.add("delta", delta);
        choice.addProperty("index", 0);
        choice.addProperty("finish_reason", reason);
        var choices = new JsonArray();
        choices.add(choice);
        var chunk = new JsonObject();
        chunk.add("choices", choices);
        return "data: " + chunk + "\n\n";
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Fixture {
        final AiStream stream;
        final HttpResponse.BodySubscriber<Void> body;
        final TestSubscription subscription = new TestSubscription();

        Fixture(int remaining) { this(remaining, LONG, LONG, LONG, 200, "text/event-stream; charset=utf-8"); }

        Fixture(int remaining, Duration total, Duration idle, Duration first, int status, String type) {
            stream = new AiStream(remaining, total, idle, first);
            body = stream.response(new HttpResponse.ResponseInfo() {
                @Override public int statusCode() { return status; }
                @Override public HttpHeaders headers() { return HttpHeaders.of(Map.of("Content-Type", List.of(type)), (a, b) -> true); }
                @Override public HttpClient.Version version() { return HttpClient.Version.HTTP_2; }
            });
            body.onSubscribe(subscription);
        }

        void feed(String data) { bytes(data.getBytes(StandardCharsets.UTF_8), false); }

        void bytes(byte[] raw, boolean split) {
            if (split) {
                for (byte value : raw) body.onNext(List.of(ByteBuffer.wrap(new byte[]{value})));
            } else {
                body.onNext(List.of(ByteBuffer.wrap(raw)));
            }
        }

        boolean futureDone() { return body.getBody().toCompletableFuture().isDone(); }

        void failure(String message) {
            require(stream.poll() instanceof AiModel.BatchFailure failure && !failure.message().contains("secret")
                    && stream.poll() == null && subscription.cancelled, message);
        }
    }

    private static final class TestSubscription implements Flow.Subscription {
        volatile boolean cancelled;
        @Override public void request(long count) { require(count == 1, "transport requested a bounded delivery"); }
        @Override public void cancel() { cancelled = true; }
    }
}
