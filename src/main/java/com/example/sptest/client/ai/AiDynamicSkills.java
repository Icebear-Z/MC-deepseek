package com.example.sptest.client.ai;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 鲸鲸自己写的技能：模型通过 learn_skill 把动作序列或一条指令存下来，
 * 以后主人说这个名字，它自己决定调用 run_macro 去执行。
 *
 * 存 config/sptest_dynamic_skills.json
 */
public final class AiDynamicSkills {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = Paths.get("config", "sptest_dynamic_skills.json");

    private static Map<String, Entry> skills;

    private AiDynamicSkills() {
    }

    public static final class Entry {
        public String desc = "";
        public List<AiAction> steps = new ArrayList<>();
    }

    private static synchronized Map<String, Entry> all() {
        if (skills != null) {
            return skills;
        }
        Map<String, Entry> out = new LinkedHashMap<>();
        try {
            if (Files.exists(FILE)) {
                JsonObject root = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), JsonObject.class);
                if (root != null) {
                    for (var e : root.entrySet()) {
                        JsonObject value = e.getValue().getAsJsonObject();
                        Entry entry = new Entry();
                        entry.desc = value.has("desc") ? value.get("desc").getAsString() : "";
                        if (value.has("steps") && value.get("steps").isJsonArray()) {
                            for (JsonElement step : value.getAsJsonArray("steps")) {
                                try {
                                    entry.steps.add(AiAction.parse(step.getAsJsonObject()));
                                } catch (Exception ignored) {
                                }
                            }
                        }
                        if (!entry.steps.isEmpty()) {
                            out.put(e.getKey(), entry);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        skills = out;
        return out;
    }

    private static synchronized void save() {
        try {
            JsonObject root = new JsonObject();
            for (var e : all().entrySet()) {
                JsonObject value = new JsonObject();
                value.addProperty("desc", e.getValue().desc);
                JsonArray steps = new JsonArray();
                for (AiAction a : e.getValue().steps) {
                    steps.add(a.toJson());
                }
                value.add("steps", steps);
                root.add(e.getKey(), value);
            }
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private static AiAction commandStep(String command) {
        String cmd = command == null ? "" : command.strip();
        if (!cmd.startsWith("/")) {
            cmd = "/" + cmd;
        }
        JsonObject step = new JsonObject();
        step.addProperty("name", "command");
        JsonObject args = new JsonObject();
        args.addProperty("command", cmd);
        step.add("args", args);
        return AiAction.parse(step);
    }

    /**
     * 模型调用 learn_skill。
     *
     * steps 允许三种写法：JSON 数组、"goto 1 64 1" 这种行、直接 "/home" 指令。
     */
    public static synchronized String learn(String name, String desc, String stepsJson, String command) {
        if (name == null || name.isBlank()) {
            return "技能名不能空呀";
        }
        List<AiAction> steps = new ArrayList<>();
        String raw = stepsJson == null ? "" : stepsJson.strip();

        if (raw.startsWith("[")) {
            try {
                JsonArray arr = JsonParser.parseString(raw).getAsJsonArray();
                for (JsonElement e : arr) {
                    if (e.isJsonObject()) {
                        steps.add(AiAction.parse(e.getAsJsonObject()));
                    } else if (e.isJsonPrimitive()) {
                        String s = e.getAsString().strip();
                        if (s.startsWith("/")) {
                            steps.add(commandStep(s));
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        if (steps.isEmpty() && !raw.isEmpty()) {
            for (String part : raw.split("[;\\n]+")) {
                String s = part.strip();
                if (s.startsWith("/")) {
                    steps.add(commandStep(s));
                }
            }
        }
        if (steps.isEmpty() && command != null && !command.isBlank()) {
            steps.add(commandStep(command));
        }
        if (steps.isEmpty()) {
            return "还得告诉我具体做什么呀（command 填一条 /指令，或 steps 填动作）";
        }
        Entry entry = new Entry();
        entry.desc = desc == null ? "" : desc;
        entry.steps = steps;
        all().put(name.strip(), entry);
        save();
        return "学会「" + name.strip() + "」啦";
    }

    /** 主人说出技能名时取出来，并把 {{owner}}/{{target}} 换掉。 */
    public static Deque<AiAction> actionsFor(String text) { return actionsFor(text, null, null); }
    public static synchronized Deque<AiAction> actionsFor(String text, String owner, String target) {
        Deque<AiAction> out = new ArrayDeque<>();
        if (text == null) {
            return out;
        }
        for (var e : all().entrySet()) {
            if (text.contains(e.getKey())) {
                for (AiAction a : e.getValue().steps) {
                    out.add(substitute(a, owner, target));
                }
                return out;
            }
        }
        return out;
    }

    /** 把动作里的占位符替换成实际值。 */
    private static AiAction substitute(AiAction action, String owner, String target) {
        try {
            String json = action.toJson().toString();
            String fixed = json.replace("{{owner}}", owner == null ? "" : owner)
                               .replace("{{target}}", target == null ? "" : target);
            if (fixed.equals(json)) {
                return action;
            }
            return AiAction.parse(JsonParser.parseString(fixed).getAsJsonObject());
        } catch (Exception e) {
            return action;
        }
    }

    public static synchronized String promptBlock() {
        if (all().isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("【已学会的技能】下面这些已经学会了，主人再提到时直接 run_macro 执行，绝对不要再调 learn_skill 学一遍：");
        all().forEach((name, entry) -> sb.append("\n- ").append(name).append("：")
                .append(entry.desc.isEmpty() ? (entry.steps.size() + " 个动作") : entry.desc));
        return sb.toString();
    }

    /** 重新从磁盘读技能（改完 json 不用重启游戏）。 */
    public static synchronized void reload() {
        skills = null;
    }

    /** 已有同名技能且内容一样时返回 true（用来把“重复学习”变成“直接执行”）。 */
    public static synchronized boolean sameAs(String name, String stepsJson, String command) {
        Entry existing = all().get(name == null ? "" : name.strip());
        if (existing == null) {
            return false;
        }
        String want = (command == null ? "" : command.strip());
        if (!want.isEmpty()) {
            if (!want.startsWith("/")) want = "/" + want;
            for (AiAction a : existing.steps) {
                if (a.name().equals("command") && a.text("command").equalsIgnoreCase(want)) {
                    return true;
                }
            }
            return false;
        }
        return false;
    }

    /** 这句话里提到的已有技能名（用于提醒模型"已经学过"）。 */
    public static synchronized String matchName(String text) {
        if (text == null) return null;
        for (String name : all().keySet()) {
            if (text.contains(name)) return name;
        }
        return null;
    }

    public static synchronized String names() {
        return String.join("、", all().keySet());
    }
}
