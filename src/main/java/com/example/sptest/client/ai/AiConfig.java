package com.example.sptest.client.ai;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.File;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** AI settings in config/sptest_ai.json; the main DeepSeek profile is unchanged. */
public final class AiConfig {
    public boolean enabled = false;
    public String baseUrl = "https://api.deepseek.com/v1";
    public String apiKey = "";
    public String model = "deepseek-flash";
    public String ownerName = "MisakiOVO_";
    public List<String> allowedPlayers = new ArrayList<>();
    public String displayName = "鲸鲸";
    public boolean replyOthers = false;
    public String speechMode = "private";
    /** 是否显示左上角 HUD 面板，用 /sptest ai hud on|off 切换 */
    public boolean hudVisible = true;
    public double followDistance = 3.5;
    public double gotoDistance = 1.6;
    public int maxActionLoops = 5;
    public int maxGoalActions = 48;
    public boolean autonomousGoals = true;
    public boolean officialDeepSeekPro = false;
    public int maxTokens = 8192;
    public double temperature = 0.6;

    public String persona = "你叫鲸鲸，是 Minecraft 世界里的一只小鲸鱼，软软的、有点黏人。\n"
            + "对主人说话软软的、会撒娇；对外人话很少、语气冷。不要把别人叫成主人。\n"
            + "说话像真人：短句，可以用「呀、啦、唔、嘿嘿、诶」。不长篇大论、不念规则。";

    private static final File FILE = new File("config/sptest_ai.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static AiConfig instance;

    public static synchronized AiConfig get() {
        if (instance == null) load();
        return instance;
    }

    public static synchronized void load() {
        AiConfig c = new AiConfig();
        if (FILE.exists()) {
            try (var reader = Files.newBufferedReader(FILE.toPath(), StandardCharsets.UTF_8)) {
                AiConfig loaded = GSON.fromJson(reader, AiConfig.class);
                if (loaded != null) c = loaded;
            } catch (Exception e) {
                System.err.println("[Sptest-AI] 无法读取 AI 配置");
            }
        }
        if (c.baseUrl == null || c.baseUrl.isBlank()) c.baseUrl = "https://api.deepseek.com/v1";
        c.baseUrl = c.baseUrl.strip().replaceFirst("/+$", "");
        if (c.ownerName == null || c.ownerName.isBlank()) c.ownerName = "MisakiOVO_";
        c.ownerName = c.ownerName.strip();
        if (c.displayName == null || c.displayName.isBlank()) c.displayName = "鲸鲸";
        if (c.allowedPlayers == null) c.allowedPlayers = new ArrayList<>();
        if (!Double.isFinite(c.followDistance)) c.followDistance = 3.5;
        if (!Double.isFinite(c.gotoDistance)) c.gotoDistance = 1.6;
        c.followDistance = Math.clamp(c.followDistance, 1.5, 16.0);
        c.gotoDistance = Math.clamp(c.gotoDistance, 0.8, 5.0);
        instance = c;
        if (!FILE.exists()) save();
    }

    public static synchronized void save() {
        if (instance == null) return;
        try {
            Files.createDirectories(FILE.toPath().getParent());
            try (var writer = Files.newBufferedWriter(FILE.toPath(), StandardCharsets.UTF_8)) {
                GSON.toJson(instance, writer);
            }
        } catch (Exception e) {
            System.err.println("[Sptest-AI] 无法保存 AI 配置");
        }
    }

    public String effectiveModel() {
        if (baseUrl == null) return configuredModel();
        try {
            return effectiveModel(URI.create(baseUrl));
        } catch (IllegalArgumentException ex) {
            return configuredModel();
        }
    }

    String effectiveModel(URI endpoint) {
        String configured = configuredModel();
        if (officialDeepSeekPro && isOfficial(endpoint)
                && (configured.equals("deepseek-chat") || configured.equals("deepseek-reasoner"))) {
            return "deepseek-v4-pro";
        }
        return configured;
    }

    static boolean isOfficial(URI endpoint) {
        return "https".equalsIgnoreCase(endpoint.getScheme()) && "api.deepseek.com".equalsIgnoreCase(endpoint.getHost())
                && (endpoint.getPort() == -1 || endpoint.getPort() == 443)
                && endpoint.getRawUserInfo() == null && endpoint.getRawQuery() == null && endpoint.getRawFragment() == null;
    }

    private String configuredModel() { return model == null || model.isBlank() ? "deepseek-chat" : model.strip(); }

    /** 保留思考功能（任何模型都开）。 */
    public boolean thinkingEnabled = true;

    public boolean isUsable() {
        return enabled && apiKey != null && !apiKey.isBlank();
    }
}
