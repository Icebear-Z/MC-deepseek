package com.example.sptest.client.ai;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 鲸鲸"学会的东西"：主人教的指令、家点、箱子位置。
 *
 * 存在 config/sptest_lessons.json，重启保留。
 * 支持的说法：
 *   记住回家是 /home
 *   学会 /sethome test 叫 设家
 *   学习一下 /tpa ID 是 tpa人
 *   记住这里是我家 / 记住这个箱子放工具 / 家在哪
 */
public final class AiLessons {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = Paths.get("config", "sptest_lessons.json");

    private static final Pattern SLASH_COMMAND = Pattern.compile("(/[^\\s，。！？]{1,40})");
    private static final Pattern ALIAS_AFTER = Pattern.compile("(?:是|叫|名为|名字叫|叫做)\\s*[「\"']?([^\\s「」\"']{1,12})[」\"']?");
    private static final Pattern QUOTED = Pattern.compile("[「\"']([^「」\"']{1,12})[」\"']");
    private static final Pattern TEACH_HOME =
            Pattern.compile("(?:记住|设置|设成?)\\s*(?:这里|这儿|这个位置|这个点)?\\s*(?:当作|作为|当|是)?\\s*(?:家|home|家点)");
    private static final Pattern TELL_HOME = Pattern.compile("(?:家|home)\\s*(?:在哪|在哪儿|在哪里|位置)");

    private static Data data;

    private AiLessons() {
    }

    private static final class Data {
        Map<String, String> commands = new LinkedHashMap<>();
        JsonObject home;
        JsonArray chests = new JsonArray();
        JsonObject warehouses = new JsonObject();
    }

    private static synchronized Data data() {
        if (data != null) {
            return data;
        }
        Data d = new Data();
        try {
            if (Files.exists(FILE)) {
                JsonObject root = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), JsonObject.class);
                if (root != null) {
                    if (root.has("commands") && root.get("commands").isJsonObject()) {
                        for (var e : root.getAsJsonObject("commands").entrySet()) {
                            d.commands.put(e.getKey(), e.getValue().getAsString());
                        }
                    }
                    if (root.has("home") && root.get("home").isJsonObject()) {
                        d.home = root.getAsJsonObject("home");
                    }
                    if (root.has("warehouses") && root.get("warehouses").isJsonObject()) {
                        d.warehouses = root.getAsJsonObject("warehouses");
                    }
                    if (root.has("chests") && root.get("chests").isJsonArray()) {
                        d.chests = root.getAsJsonArray("chests");
                    }
                }
            }
        } catch (Exception ignored) {
        }
        data = d;
        return d;
    }

    private static synchronized void save() {
        try {
            JsonObject root = new JsonObject();
            JsonObject cmds = new JsonObject();
            data().commands.forEach(cmds::addProperty);
            root.add("commands", cmds);
            if (data().home != null) {
                root.add("home", data().home);
            }
            root.add("chests", data().chests == null ? new JsonArray() : data().chests);
            root.add("warehouses", data().warehouses == null ? new JsonObject() : data().warehouses);
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    /** 处理"学习"类的话；不是学习请求就返回 null。 */
    public static synchronized String teach(com.example.sptest.client.alt.AltSession session, String text) {
        if (text == null) {
            return null;
        }
        String s = text.strip();

        // 1) 句子里出现 /命令 -> 学一条指令
        Matcher slash = SLASH_COMMAND.matcher(s);
        if (slash.find()) {
            String command = slash.group(1).strip();
            String alias = extractAlias(s, command);
            if (alias.isEmpty()) {
                alias = command.substring(1).split("\\s+")[0];
            }
            data().commands.put(alias, command);
            save();
            return "学会啦，以后你说「" + alias + "」我就打 " + command;
        }

        // 2) 记家点
        if (TEACH_HOME.matcher(s).find() && session != null && session.getPlayer() != null) {
            JsonObject home = new JsonObject();
            home.addProperty("x", Math.floor(session.getPlayer().method_23317()));
            home.addProperty("y", Math.floor(session.getPlayer().method_23318()));
            home.addProperty("z", Math.floor(session.getPlayer().method_23321()));
            home.addProperty("dim", String.valueOf(session.getWorld() == null ? "" : session.getWorld().method_27983()));
            data().home = home;
            save();
            return "记住这个家啦，就在 " + home.get("x").getAsInt() + " " + home.get("y").getAsInt()
                    + " " + home.get("z").getAsInt();
        }

        // 3) 记箱子
        if (s.contains("记住") && s.contains("箱子") && session != null && session.getPlayer() != null) {
            JsonObject chest = new JsonObject();
            chest.addProperty("x", Math.floor(session.getPlayer().method_23317()));
            chest.addProperty("y", Math.floor(session.getPlayer().method_23318()));
            chest.addProperty("z", Math.floor(session.getPlayer().method_23321()));
            chest.addProperty("note", s.replace("记住", "").strip());
            data().chests.add(chest);
            save();
            return "记下这个箱子啦，以后要找东西我直接来这儿。";
        }

        // 4) 问家在哪
        if (TELL_HOME.matcher(s).find()) {
            JsonObject home = data().home;
            if (home == null) {
                return "你还没给我设家呀，说一句「记住这里是我家」就行。";
            }
            return "家在 " + home.get("x").getAsInt() + " " + home.get("y").getAsInt()
                    + " " + home.get("z").getAsInt() + " 呀。";
        }
        return null;
    }

    private static String extractAlias(String text, String command) {
        String rest = text.replace(command, " ").strip();
        Matcher m = ALIAS_AFTER.matcher(rest);
        if (m.find()) {
            return m.group(1).strip();
        }
        Matcher q = QUOTED.matcher(text);
        if (q.find()) {
            return q.group(1).strip();
        }
        return "";
    }

    /** 给模型的提示词片段：列出学会的指令。 */
    public static synchronized String promptBlock() {
        if (data().commands.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("主人教过你的指令（可以直接用，不必再问）：");
        data().commands.forEach((k, v) -> sb.append("\n- 说「").append(k).append("」→ 执行 ").append(v));
        return sb.toString();
    }

    /** 主人说的是不是某个学会的触发词；是就返回要执行的命令。 */
    public static synchronized String commandFor(String text) {
        if (text == null || data().commands.isEmpty()) {
            return null;
        }
        String s = text.strip();
        for (Map.Entry<String, String> e : data().commands.entrySet()) {
            if (s.contains(e.getKey())) {
                return e.getValue();
            }
        }
        // 也允许直接说命令名，例如「tpa」
        for (Map.Entry<String, String> e : data().commands.entrySet()) {
            String name = e.getValue().replace("/", "").split("\\s+")[0];
            if (!name.isEmpty() && s.contains(name)) {
                return e.getValue();
            }
        }
        return null;
    }

    /** 按名字精确取命令（给 learned_command 技能用）。 */
    public static synchronized String commandByName(String name) {
        if (name == null || name.isBlank()) return null;
        for (var e : data().commands.entrySet()) {
            if (e.getKey().equalsIgnoreCase(name.strip())) return e.getValue();
        }
        for (var e : data().commands.entrySet()) {
            if (e.getKey().contains(name.strip())) return e.getValue();
        }
        return null;
    }

    /** 找"回家/回主城"这类命令。 */
    public static synchronized String homeCommand() {
        for (var e : data().commands.entrySet()) {
            String k = e.getKey();
            if (k.contains("回家") || k.contains("回主城") || k.equalsIgnoreCase("home")) {
                return e.getValue();
            }
        }
        return null;
    }

    /** 记下的家坐标；没有返回 null。 */
    public static synchronized double[] homePosition() {
        JsonObject home = data().home;
        if (home == null) {
            return null;
        }
        try {
            return new double[]{home.get("x").getAsDouble(), home.get("y").getAsDouble(), home.get("z").getAsDouble()};
        } catch (Exception e) {
            return null;
        }
    }


    /** 登记一个仓库：家点 + 周围所有箱子坐标。 */
    public static synchronized void saveWarehouse(String alias, double[] home, java.util.List<double[]> boxes, String dim) {
        JsonObject w = new JsonObject();
        if (home != null) {
            JsonArray h = new JsonArray();
            h.add(home[0]); h.add(home[1]); h.add(home[2]);
            w.add("home", h);
        }
        JsonArray b = new JsonArray();
        for (double[] p : boxes) {
            JsonArray one = new JsonArray();
            one.add(p[0]); one.add(p[1]); one.add(p[2]);
            b.add(one);
        }
        w.add("boxes", b);
        w.addProperty("dim", dim == null ? "" : dim);
        data().warehouses.add(alias.strip(), w);
        save();
    }

    /** 给模型的仓库清单。 */
    public static synchronized String warehousesPrompt() {
        JsonObject ws = data().warehouses;
        if (ws == null || ws.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("主人登记的仓库（名字 → 家点和箱子数）：");
        for (var e : ws.entrySet()) {
            JsonObject w = e.getValue().getAsJsonObject();
            int n = w.has("boxes") ? w.getAsJsonArray("boxes").size() : 0;
            sb.append("\n- ").append(e.getKey()).append("：").append(n).append(" 个箱子");
            if (w.has("boxes")) {
                JsonArray b = w.getAsJsonArray("boxes");
                for (int i = 0; i < Math.min(3, b.size()); i++) {
                    JsonArray p = b.get(i).getAsJsonArray();
                    sb.append(" (").append(p.get(0).getAsInt()).append(",").append(p.get(1).getAsInt())
                      .append(",").append(p.get(2).getAsInt()).append(")");
                }
            }
        }
        return sb.toString();
    }
    public static synchronized String list() {
        if (data().commands.isEmpty() && data().home == null) {
            return "我还什么都没学会呢。";
        }
        StringBuilder sb = new StringBuilder();
        if (!data().commands.isEmpty()) {
            sb.append("会的指令：");
            data().commands.forEach((k, v) -> sb.append(k).append("→").append(v).append(" "));
        }
        if (data().home != null) {
            sb.append("家：").append(data().home.get("x").getAsInt()).append(" ")
              .append(data().home.get("y").getAsInt()).append(" ")
              .append(data().home.get("z").getAsInt());
        }
        return sb.toString().strip();
    }
}
