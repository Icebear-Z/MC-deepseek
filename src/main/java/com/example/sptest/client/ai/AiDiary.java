package com.example.sptest.client.ai;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 鲸鲸的日记本：每完成一件事，就用第一人称写一句人话，落到
 * {@code config/sptest_diary/<小号>-<日期>.md}。
 *
 * 写日记是异步的，不会拖慢游戏；模型调用失败时退化成一句简单记录。
 */
public final class AiDiary {

    private static final Gson GSON = new Gson();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private AiDiary() {
    }

    public static Path directory() {
        return Paths.get("config", "sptest_diary");
    }

    /**
     * 记录一次任务。
     *
     * @param alt    小号名（用作文件名）
     * @param owner  主人名字
     * @param task   主人交给它的事
     * @param result 实际结果（已经是一句人话）
     */
    public static void record(String alt, String owner, String task, String result) {
        if (alt == null || alt.isBlank()) {
            return;
        }
        String safeAlt = alt.replaceAll("[^A-Za-z0-9_-]", "_");
        Path file = directory().resolve(safeAlt + "-" + LocalDateTime.now().format(DAY) + ".md");
        String stamp = LocalDateTime.now().format(CLOCK);
        String fallback = "- " + stamp + " " + plain(task, result) + "\n";

        Thread worker = new Thread(() -> {
            String line = write(owner, task, result);
            append(file, line == null ? fallback : line);
        }, "sptest-ai-diary");
        worker.setDaemon(true);
        worker.start();
    }

    /** 让模型用鲸鲸的口吻写一句日记。 */
    private static String write(String owner, String task, String result) {
        AiConfig cfg = AiConfig.get();
        if (!cfg.isUsable()) {
            return null;
        }
        try {
            JsonArray messages = new JsonArray();
            JsonObject sys = new JsonObject();
            sys.addProperty("role", "system");
            sys.addProperty("content",
                    "你要用第一人称写一句 Minecraft 日记，就像一个小孩子在记事本上写字。\n"
                    + "要求：一句话，最多 40 个字；口语化，可以带「嘿嘿」「呀」「唔」；\n"
                    + "不解释、不总结、不讲道理、不提自己是程序或模型；不写坐标和玩家 ID 以外的隐私。\n"
                    + "只输出这句话本身，不要引号、不要前缀。");
            messages.add(sys);

            JsonObject user = new JsonObject();
            user.addProperty("role", "user");
            user.addProperty("content", "主人：" + nz(owner) + "\n我做的事：" + clean(task)
                    + "\n结果：" + clean(result));
            messages.add(user);

            JsonObject body = new JsonObject();
            body.addProperty("model", cfg.effectiveModel());
            body.add("messages", messages);
            boolean reasonerBody = cfg.effectiveModel().toLowerCase().contains("reasoner");
            body.addProperty("max_tokens", reasonerBody ? 2000 : 200);
            if (!reasonerBody) {
                body.addProperty("temperature", 0.9);
            }

            HttpRequest request = HttpRequest.newBuilder(URI.create(cfg.baseUrl + "/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + cfg.apiKey.strip())
                    .timeout(Duration.ofSeconds(20))
                    .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return null;
            }
            JsonObject root = GSON.fromJson(response.body(), JsonObject.class);
            JsonArray choices = root.getAsJsonArray("choices");
            if (choices == null || choices.isEmpty()) {
                return null;
            }
            String text = choices.get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString();
            text = clean(text);
            if (text.isEmpty()) {
                return null;
            }
            return "- " + LocalDateTime.now().format(CLOCK) + " " + text + "\n";
        } catch (Throwable t) {
            return null;
        }
    }

    private static void append(Path file, String line) {
        try {
            Files.createDirectories(file.getParent());
            boolean fresh = !Files.exists(file);
            if (fresh) {
                String head = "# 鲸鲸的日记 · " + LocalDateTime.now().format(DAY) + "\n\n";
                Files.writeString(file, head, StandardCharsets.UTF_8);
            }
            Files.writeString(file, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
    }

    /** 去掉换行、控制字符、超长内容，避免写坏文件。 */
    private static String clean(String text) {
        if (text == null) {
            return "";
        }
        String s = text.replaceAll("[\\r\\n\\t]+", " ").replaceAll("[\\p{Cc}\\p{Cf}]", "").strip();
        if (s.length() > 120) {
            s = s.substring(0, 120) + "…";
        }
        return s;
    }

    /** 兜底文案：把「技能结果」揉成一句人话，别暴露内部字符串。 */
    private static String plain(String task, String result) {
        String t = clean(task);
        String r = clean(result);
        // 去掉 "container_open：成功。" 这类前缀
        r = r.replaceAll("^[A-Za-z_]+：?[^。]*。", "");
        r = r.replaceAll("^[A-Za-z_]+\\s*", "");
        if (r.isBlank()) r = "做完啦";
        String outText = t.isBlank() ? r : (t + "，最后" + r);
        return outText.length() > 90 ? outText.substring(0, 90) : outText;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
