package com.example.sptest.client.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

final class AiStream implements AiModel.BatchStream {
    static final int MAX_WIRE_BYTES = 2 * 1024 * 1024;
    static final int MAX_FRAME_BYTES = 64 * 1024;
    static final int MAX_RECORD_BYTES = 16 * 1024;
    private static final int MAX_RECORDS = AiModel.MAX_BATCH_ACTIONS + 2; // Start and terminal record.
    private static final Set<String> ACTIONS = Set.of("goto", "look", "wait", "explore");
    private static final ScheduledThreadPoolExecutor CLOCK = new ScheduledThreadPoolExecutor(1, task -> {
        Thread thread = new Thread(task, "sptest-ai-stream-timeouts");
        thread.setDaemon(true);
        return thread;
    });
    static { CLOCK.setRemoveOnCancelPolicy(true); }

    private final ArrayDeque<AiModel.BatchRecord> records = new ArrayDeque<>();
    private final CompletableFuture<Void> body = new CompletableFuture<>();
    private final int remaining;
    private final long started = System.nanoTime();
    private final long totalNanos;
    private final long idleNanos;
    private final long firstRecordNanos;
    private long lastBytes = started;
    private boolean hasStarted;
    private boolean closed;
    private ScheduledFuture<?> clock;
    private CompletableFuture<?> wire;
    private Flow.Subscription subscription;

    AiStream(int remaining, Duration total, Duration idle, Duration firstRecord) {
        if (remaining < 1 || remaining > AiModel.MAX_BATCH_ACTIONS) throw new IllegalArgumentException();
        this.remaining = remaining;
        totalNanos = total.toNanos();
        idleNanos = idle.toNanos();
        firstRecordNanos = firstRecord.toNanos();
        synchronized (this) { scheduleCheck(started); }
    }

    static AiModel.BatchStream rejected(String message) {
        return new AiModel.BatchStream() {
            private AiModel.BatchRecord pending = new AiModel.BatchFailure(message);
            @Override public synchronized AiModel.BatchRecord poll() {
                var record = pending;
                pending = null;
                return record;
            }
            @Override public synchronized void cancel() { pending = null; }
        };
    }

    void attach(CompletableFuture<?> future) {
        synchronized (this) {
            if (!closed) wire = future;
        }
        future.whenComplete((response, problem) -> {
            if (problem != null) fail("DeepSeek 批处理连接中断或超时");
        });
        if (!isOpen()) future.cancel(true);
    }

    HttpResponse.BodySubscriber<Void> response(HttpResponse.ResponseInfo info) {
        if (info.statusCode() != 200) {
            fail("DeepSeek HTTP " + info.statusCode());
        } else {
            String type = info.headers().firstValue("Content-Type").orElse("");
            if (!type.split(";", 2)[0].strip().equalsIgnoreCase("text/event-stream")) {
                fail("DeepSeek 批处理没有返回 SSE");
            }
        }
        return new Body();
    }

    @Override public synchronized AiModel.BatchRecord poll() { return records.pollFirst(); }

    @Override public void cancel() { end(null, true); }

    void fail(String message) { end(new AiModel.BatchFailure(message), false); }

    private void end(AiModel.BatchRecord terminal, boolean cancel) {
        Flow.Subscription cancelSubscription;
        CompletableFuture<?> cancelWire;
        synchronized (this) {
            if (cancel) records.clear();
            if (closed) return;
            if (terminal instanceof AiModel.BatchEnd && deadline(System.nanoTime()) <= 0) {
                terminal = new AiModel.BatchFailure("DeepSeek 批处理超时");
            }
            closed = true;
            if (clock != null) clock.cancel(false);
            if (terminal instanceof AiModel.BatchFailure) records.clear();
            if (terminal != null) records.addLast(terminal);
            cancelSubscription = subscription;
            cancelWire = wire;
            subscription = null;
            wire = null;
        }
        // Call into the transport outside the queue lock; it can run callbacks inline.
        if (cancelSubscription != null) cancelSubscription.cancel();
        if (cancelWire != null) cancelWire.cancel(true);
        body.complete(null);
    }

    private synchronized boolean isOpen() { return !closed; }

    private synchronized boolean bind(Flow.Subscription value) {
        if (closed || subscription != null) return false;
        subscription = value;
        return true;
    }

    private synchronized boolean publish(AiModel.BatchRecord record) {
        if (closed) return false;
        require(deadline(System.nanoTime()) > 0 && records.size() < MAX_RECORDS - 1);
        if (record instanceof AiModel.BatchStart) hasStarted = true;
        records.addLast(record);
        return true;
    }

    private synchronized boolean receivedBytes() {
        if (closed) return false;
        long now = System.nanoTime();
        require(deadline(now) > 0);
        lastBytes = now;
        return true;
    }

    private long deadline(long now) {
        long remainingNanos = Math.min(totalNanos - (now - started), idleNanos - (now - lastBytes));
        return hasStarted ? remainingNanos : Math.min(remainingNanos, firstRecordNanos - (now - started));
    }

    private void scheduleCheck(long now) {
        clock = CLOCK.schedule(this::checkDeadline, Math.max(0, deadline(now)), TimeUnit.NANOSECONDS);
    }

    private void checkDeadline() {
        synchronized (this) {
            if (closed) return;
            long now = System.nanoTime();
            if (deadline(now) > 0) {
                scheduleCheck(now);
                return;
            }
        }
        fail("DeepSeek 批处理超时");
    }

    private final class Body implements HttpResponse.BodySubscriber<Void> {
        private final Decoder decoder = new Decoder();
        private Flow.Subscription transport;

        @Override public CompletionStage<Void> getBody() { return body; }

        @Override public void onSubscribe(Flow.Subscription value) {
            if (bind(value)) {
                transport = value;
                value.request(1);
            } else {
                value.cancel();
            }
        }

        @Override public void onNext(List<ByteBuffer> buffers) {
            if (!isOpen()) return;
            try {
                for (ByteBuffer bytes : buffers) {
                    if (bytes.hasRemaining()) {
                        if (!receivedBytes()) return;
                        decoder.accept(bytes);
                    }
                }
                if (decoder.done) {
                    // Reject trailing partial frames already present in this delivery, without waiting for EOF.
                    require(decoder.line.size() == 0 && decoder.data.isEmpty());
                    end(decoder.fallback ? new AiModel.BatchFailure("这一步需要普通决策") : decoder.batchEnd, false);
                } else if (isOpen()) {
                    transport.request(1);
                }
            } catch (IOException | RuntimeException ex) {
                fail("DeepSeek 批处理流格式不正确、超时或超出限制");
            }
        }

        @Override public void onError(Throwable problem) {
            fail("DeepSeek 批处理连接中断");
        }

        @Override public void onComplete() {
            if (!decoder.done) fail("DeepSeek 批处理流未正常结束");
        }
    }

    // The subscriber processes a bounded byte stream and hands only typed records across threads.
    private final class Decoder {
        private final ByteArrayOutputStream line = new ByteArrayOutputStream();
        private final StringBuilder data = new StringBuilder();
        private final StringBuilder content = new StringBuilder();
        private int bytesSeen;
        private int frameBytes;
        private boolean afterCr;
        private boolean firstLine = true;
        private int expected;
        private int next = 1;
        private boolean fallback;
        private AiModel.BatchEnd batchEnd;
        private boolean stopped;
        private boolean done;

        void accept(ByteBuffer bytes) throws IOException {
            require(bytes.remaining() <= MAX_WIRE_BYTES - bytesSeen);
            bytesSeen += bytes.remaining();
            while (bytes.hasRemaining()) {
                byte value = bytes.get();
                if (afterCr) {
                    afterCr = false;
                    if (value == '\n') continue;
                }
                require(++frameBytes <= MAX_FRAME_BYTES);
                if (value == '\r' || value == '\n') {
                    acceptLine(StandardCharsets.UTF_8.newDecoder()
                            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                            .decode(ByteBuffer.wrap(line.toByteArray())).toString());
                    line.reset();
                    afterCr = value == '\r';
                } else {
                    line.write(value);
                }
            }
        }

        private void acceptLine(String value) throws IOException {
            if (firstLine) {
                firstLine = false;
                if (value.startsWith("\uFEFF")) value = value.substring(1);
            }
            if (value.isEmpty()) {
                if (!data.isEmpty()) {
                    require(!done);
                    acceptEvent(data.substring(0, data.length() - 1));
                    data.setLength(0);
                }
                frameBytes = 0;
            } else if (!value.startsWith(":")) {
                require(!done);
                int colon = value.indexOf(':');
                require(colon >= 0 && value.substring(0, colon).equals("data"));
                int from = colon + 1;
                if (from < value.length() && value.charAt(from) == ' ') from++;
                data.append(value, from, value.length()).append('\n');
            }
        }

        private void acceptEvent(String event) throws IOException {
            if (event.equals("[DONE]")) {
                require(stopped && (fallback || batchEnd != null));
                done = true;
                return;
            }
            require(!stopped);
            JsonObject chunk = json(event);
            require(!chunk.has("error") && chunk.get("choices") instanceof JsonArray);
            var choices = chunk.getAsJsonArray("choices");
            require(choices.size() == 1 && choices.get(0).isJsonObject());
            JsonObject choice = choices.get(0).getAsJsonObject();
            if (choice.has("index")) require(integer(choice.get("index")) == 0);
            require(choice.get("delta") instanceof JsonObject);
            JsonElement reason = choice.get("finish_reason");
            boolean stop = reason != null && !reason.isJsonNull();
            if (stop) require(AiAction.string(reason, "finish_reason").equals("stop"));
            JsonElement text = choice.getAsJsonObject("delta").get("content");
            if (text != null && !text.isJsonNull()) append(AiAction.string(text, "content"));
            if (stop) {
                if (!content.isEmpty()) readRecord();
                require(fallback || batchEnd != null);
                stopped = true;
            }
        }

        private void append(String text) throws IOException {
            for (int from = 0; from < text.length();) {
                int newline = text.indexOf('\n', from);
                int to = newline < 0 ? text.length() : newline;
                require(to - from <= MAX_RECORD_BYTES - content.length());
                content.append(text, from, to);
                if (newline < 0) break;
                readRecord();
                from = newline + 1;
            }
        }

        private void readRecord() throws IOException {
            String record = content.toString();
            content.setLength(0);
            if (record.endsWith("\r")) record = record.substring(0, record.length() - 1);
            require(!fallback && batchEnd == null && record.getBytes(StandardCharsets.UTF_8).length <= MAX_RECORD_BYTES);
            JsonObject object = json(record);
            switch (AiAction.string(object.get("type"), "type")) {
                case "start" -> {
                    require(expected == 0 && object.keySet().equals(Set.of("type", "count")));
                    expected = integer(object.get("count"));
                    require(expected >= 1 && expected <= remaining);
                    publish(new AiModel.BatchStart(expected));
                }
                case "action" -> {
                    require(object.keySet().equals(Set.of("type", "seq", "action")) && next <= expected
                            && integer(object.get("seq")) == next && object.get("action") instanceof JsonObject);
                    AiAction action = AiAction.parse(object.getAsJsonObject("action"));
                    require(ACTIONS.contains(action.name()));
                    publish(new AiModel.BatchAction(next++, action));
                }
                case "repeat" -> {
                    require(object.keySet().equals(Set.of("type", "seq", "count")) && next <= expected
                            && integer(object.get("seq")) == next);
                    int count = integer(object.get("count"));
                    require(count >= 1 && count <= expected - next + 1);
                    publish(new AiModel.BatchRepeat(next, count));
                    next += count;
                }
                case "end" -> {
                    require(object.keySet().equals(Set.of("type", "replan")) && expected > 0 && next == expected + 1);
                    var replan = object.get("replan");
                    require(replan instanceof JsonPrimitive primitive && primitive.isBoolean());
                    batchEnd = new AiModel.BatchEnd(replan.getAsBoolean());
                }
                case "fallback" -> {
                    require(expected == 0 && object.keySet().equals(Set.of("type")));
                    fallback = true;
                }
                default -> throw new IllegalArgumentException();
            }
        }
    }

    private static JsonObject json(String value) throws IOException {
        try (var reader = new JsonReader(new StringReader(value))) {
            reader.setStrictness(Strictness.STRICT);
            var parsed = readValue(reader, 0);
            require(parsed instanceof JsonObject && reader.peek() == JsonToken.END_DOCUMENT);
            return parsed.getAsJsonObject();
        }
    }

    // Gson's tree parser accepts duplicate object keys. Reject them before schema validation.
    private static JsonElement readValue(JsonReader reader, int depth) throws IOException {
        require(depth <= 24);
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                var object = new JsonObject();
                reader.beginObject();
                while (reader.hasNext()) {
                    String key = reader.nextName();
                    require(!object.has(key));
                    object.add(key, readValue(reader, depth + 1));
                }
                reader.endObject();
                yield object;
            }
            case BEGIN_ARRAY -> {
                var array = new JsonArray();
                reader.beginArray();
                while (reader.hasNext()) array.add(readValue(reader, depth + 1));
                reader.endArray();
                yield array;
            }
            case STRING -> new JsonPrimitive(reader.nextString());
            case NUMBER -> new JsonPrimitive(new BigDecimal(reader.nextString()));
            case BOOLEAN -> new JsonPrimitive(reader.nextBoolean());
            case NULL -> { reader.nextNull(); yield JsonNull.INSTANCE; }
            default -> throw new IllegalArgumentException();
        };
    }

    private static int integer(JsonElement value) {
        require(value instanceof JsonPrimitive primitive && primitive.isNumber());
        return value.getAsBigDecimal().intValueExact();
    }

    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException();
    }
}
