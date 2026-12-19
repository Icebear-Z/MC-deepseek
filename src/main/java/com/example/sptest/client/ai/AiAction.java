package com.example.sptest.client.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.minecraft.class_1308;

/** The same skill definitions drive the prompt and validate model input. */
public final class AiAction {
    private static final Pattern PLAYER = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final Pattern ID = Pattern.compile("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]{1,70}");
    private static final Pattern DISPLAY = Pattern.compile("(?=.*\\S)[^\\p{Cc}\\p{Zl}\\p{Zp}§]{1,80}", Pattern.UNICODE_CHARACTER_CLASS);
    static final int MAX_EXPLORE_EXCLUSIONS = 256;
    private static final Map<String, Skill> SKILLS = Map.ofEntries(
            skill("goto", "走到同维度的坐标", num("x", -30000000, 30000000), num("y", -2048, 2048), num("z", -30000000, 30000000)),
            skill("follow", "持续跟着玩家；不用重复发送", str("target", PLAYER)),
            skill("explore", "在已加载范围内步行到一个新站点，观察后停下；可用 exclude 排除同维度已到过的站点，继续探索需重新观察后再决定", exploreExclusionsParam()),
            skill("mine", "仅用于未指定位置的按种类采集，由 Baritone 搜索；按新增掉落物计数，可指定 item", str("block", ID), integer("count", 1, 64), optional("item", ID)),
            skill("break_block", "只破坏坐标指定的一块可触及方块；block 填观察到的方块 ID，本地自动选工具并瞄准", str("block", ID), integer("x", -30000000, 30000000), integer("y", -2048, 2048), integer("z", -30000000, 30000000)),
            skill("place", "把手持方块放在所点方块的指定面：0下、1上、2北、3南、4西、5东", integer("x", -30000000, 30000000), integer("y", -2048, 2048), integer("z", -30000000, 30000000), integer("face", 0, 5)),
            skill("npc", "与附近指定实体交互", integer("id", 0, Integer.MAX_VALUE)),
            skill("eat", "吃背包中的食物；可指定物品", optional("item", ID)),
            skill("drop", "丢出指定数量的物品；仅在明确要求时使用，item=all 表示不限制物品种类", str("item", ID), integer("count", 1, 64)),
            skill("container_open", "走近并查看指定箱子或木桶；必须填完整 x/y/z 或已登记的 warehouse 别名，二选一", optionalInteger("x", -30000000, 30000000), optionalInteger("y", -2048, 2048), optionalInteger("z", -30000000, 30000000), alias("warehouse", true)),
            skill("container_deposit", "走近指定容器并存入物品；必须填完整 x/y/z 或 warehouse 别名，二选一；display 可精确匹配显示名", optionalInteger("x", -30000000, 30000000), optionalInteger("y", -2048, 2048), optionalInteger("z", -30000000, 30000000), alias("warehouse", true), str("item", ID), integer("count", 1, 64), optional("display", DISPLAY)),
            skill("container_withdraw", "走近指定容器并取到背包；必须填完整 x/y/z 或 warehouse 别名，二选一；display 可精确匹配显示名；give=true 仅用于主人明确要求取出后交给他", optionalInteger("x", -30000000, 30000000), optionalInteger("y", -2048, 2048), optionalInteger("z", -30000000, 30000000), alias("warehouse", true), str("item", ID), integer("count", 1, 64), optional("display", DISPLAY), optionalFlag("give")),
            skill("warehouse_register", "按主人明确要求登记仓库：确认 x/y/z 上的箱子或木桶，在旁设置家点，绑定 alias；未指定名字时可用“仓库”", integer("x", -30000000, 30000000), integer("y", -2048, 2048), integer("z", -30000000, 30000000), alias("alias", false)),
            skill("container_memory", "给主人列出已确认的容器记忆；只读，不打开容器，也不保证物品还在"),
            skill("drophand", "丢手上一个或整组：count=1 或 64", integer("count", 1, 64)),
            skill("select", "选中快捷栏槽位", integer("slot", 0, 8)),
            skill("move", "把背包物品挪到快捷栏", str("item", ID), integer("slot", 0, 8)),
            skill("plant", "种下指定物品", str("item", ID), integer("count", 1, 64)),
            skill("look", "转头", num("yaw", -360, 360), num("pitch", -90, 90)),
            skill("wait", "等一小会儿", integer("ticks", 1, 100)),
            skill("use", "用手上的物品或与准星下的方块交互"),
            skill("sneak", "蹲下"),
            skill("stand", "取消蹲下"),
            skill("attack", "攻击一次附近的游戏实体，仅在明确要求时使用", integer("id", 0, Integer.MAX_VALUE)),
            skill("guard", "护卫：跟着主人不超过 3 格，10 格内出现生物就用 PVP 打法击杀，饥饿时优先吃东西", str("target", PLAYER)),
            skill("pvp", "打玩家：自动拉近距离、按冷却攻击、血量低先吃东西，直到目标死亡或超出范围", integer("id", 0, Integer.MAX_VALUE)),
            skill("hunt", "追击并尝试击杀同一个已观察到的非玩家生物，遇到阻碍就停；仅限玩家明确要求击杀", integer("id", 0, Integer.MAX_VALUE)),
            skill("stop", "停下当前 AI 技能并结束任务"),
            skill("warehouse_scan", "把你脚下当作仓库的家点，扫描周围 16 格内所有箱子/木桶，一起登记成仓库：alias 仓库名", str("alias", DISPLAY)),
            skill("warehouse_delete", "删除仓库登记：alias 填仓库名，all=true 表示删掉当前维度全部仓库", alias("alias", true), optionalFlag("all")),
            skill("inspect_hand", "读取自己手上物品的完整信息：名称、数量、附魔、属性、NBT 组件", optional("slot", DISPLAY)),
            skill("command", "直接执行一条服务器指令，例如 /home、/tpa 玩家名、/spawn；command 要带斜杠", str("command", DISPLAY)),
            skill("learned_command", "执行主人教过的指令：name 用提示词里列出的触发词，例如 回家、tpa人", str("name", DISPLAY)),
            skill("run_macro", "执行你自己写过并保存的技能：name 用提示词里列出的技能名", str("name", DISPLAY)),
            skill("learn_skill", "把主人教的东西存成你自己的技能：name 名字，desc 说明；steps 是动作数组 JSON，command 是单条服务器指令（二选一）", raw("name", false), raw("desc", true), raw("steps", true), raw("command", true))
    );
    private static final String DOCS = SKILLS.entrySet().stream().sorted(Map.Entry.comparingByKey())
            .map(e -> e.getKey() + '(' + java.util.Arrays.stream(e.getValue().params)
                    .map(Param::doc).collect(Collectors.joining(", ")) + "): " + e.getValue().description)
            .collect(Collectors.joining("\n"));

    record ExploreOrigin(String dimension, AiMemory.Position point) {}

    private final String name;
    private final JsonObject args;
    private final ExploreOrigin exploreOrigin;
    private final class_1308 huntTarget;

    private AiAction(String name, JsonObject args) { this(name, args, null, null); }

    private AiAction(String name, JsonObject args, ExploreOrigin exploreOrigin, class_1308 huntTarget) {
        this.name = name;
        this.args = args;
        this.exploreOrigin = exploreOrigin;
        this.huntTarget = huntTarget;
    }

    ExploreOrigin exploreOrigin() { return exploreOrigin; }
    AiAction withExploreOrigin(ExploreOrigin origin) { return new AiAction(name, args, origin, huntTarget); }

    class_1308 huntTarget() { return huntTarget; }
    AiAction withHuntTarget(class_1308 mob, ExploreOrigin origin) {
        Objects.requireNonNull(mob);
        if (!name.equals("hunt") || integer("id") != mob.method_5628()) {
            throw new IllegalArgumentException("狩猎动作与指定目标不匹配");
        }
        return new AiAction(name, args, origin, mob);
    }

    static AiAction huntTarget(class_1308 mob, ExploreOrigin origin) {
        JsonObject args = new JsonObject();
        args.addProperty("id", Objects.requireNonNull(mob).method_5628());
        return new AiAction("hunt", args, origin, mob);
    }

    public String name() { return name; }
    public boolean has(String key) { return args.has(key); }
    public String text(String key) { return args.has(key) ? args.get(key).getAsString() : ""; }
    public double number(String key) { return args.get(key).getAsDouble(); }
    public int integer(String key) { return args.get(key).getAsInt(); }
    public boolean flag(String key) { return args.has(key) && args.get(key).getAsBoolean(); }
    static String docs() { return DOCS; }
    static boolean known(String name) { return SKILLS.containsKey(name); }

    static AiAction parse(JsonObject object) {
        if (!object.keySet().stream().allMatch(Set.of("name", "args")::contains)) {
            throw new IllegalArgumentException("action 只能包含 name 和 args");
        }
        String name = string(object.get("name"), "动作名");
        if (!SKILLS.containsKey(name)) {
            throw new IllegalArgumentException("未知技能");
        }
        JsonElement argsValue = object.get("args");
        if (argsValue == null || !argsValue.isJsonObject()) {
            throw new IllegalArgumentException("args 必须是对象，无参数时用 {}");
        }
        JsonObject input = argsValue.getAsJsonObject();
        Skill skill = SKILLS.get(name);
        JsonObject checked = new JsonObject();
        for (Param p : skill.params) {
            JsonElement v = input.get(p.key);
            if (p.optional && (v == null || (v.isJsonNull() && !p.location() && !p.exploreExclusions()))) {
                continue;
            }
            if (p.raw) {
                if (v instanceof JsonPrimitive primitive) {
                    if (primitive.isString()) checked.addProperty(p.key, primitive.getAsString());
                    else checked.addProperty(p.key, primitive.getAsString());
                } else {
                    checked.addProperty(p.key, v.toString());
                }
            } else if (p.alias) {
                String value = string(v, p.key);
                if (!AiMemory.validAlias(value)) throw new IllegalArgumentException(p.key + " 格式不对");
                checked.addProperty(p.key, value.strip());
            } else if (p.flag) {
                if (!(v instanceof JsonPrimitive primitive) || !primitive.isBoolean()) {
                    throw new IllegalArgumentException(p.key + " 必须是布尔值");
                }
                // Omitted and explicitly false are the same action.
                if (primitive.getAsBoolean()) checked.addProperty(p.key, true);
            } else if (p.exploreExclusions()) {
                JsonArray exclusions = writeExploreExclusions(readExploreExclusions(v));
                if (!exclusions.isEmpty()) checked.add(p.key, exclusions);
            } else if (p.pattern != null) {
                String value = string(v, p.key);
                if (!p.pattern.matcher(value).matches()) {
                    throw new IllegalArgumentException(p.key + " 格式不对");
                }
                checked.addProperty(p.key, value);
            } else {
                if (!(v instanceof JsonPrimitive primitive) || !primitive.isNumber()) {
                    throw new IllegalArgumentException(p.key + " 必须是数字");
                }
                double value = primitive.getAsDouble();
                if (!Double.isFinite(value) || value < p.min || value > p.max || (p.integer && value != Math.rint(value))) {
                    throw new IllegalArgumentException(p.key + " 超出有效范围");
                }
                if (p.integer) {
                    checked.addProperty(p.key, (int) value);
                } else {
                    checked.addProperty(p.key, value == 0 ? 0 : value);
                }
            }
        }
        if (input.keySet().stream().anyMatch(key -> java.util.Arrays.stream(skill.params).noneMatch(p -> p.key.equals(key)))) {
            throw new IllegalArgumentException("技能包含未定义的参数");
        }
        if (name.equals("container_open") || name.equals("container_deposit") || name.equals("container_withdraw")) {
            int coordinates = (checked.has("x") ? 1 : 0) + (checked.has("y") ? 1 : 0) + (checked.has("z") ? 1 : 0);
            if (checked.has("warehouse") ? coordinates != 0 : coordinates != 3) {
                throw new IllegalArgumentException("容器目标必须是完整 x/y/z 或 warehouse 别名，二选一");
            }
        }
        if ((name.equals("container_deposit") || name.equals("container_withdraw")) && checked.get("item").getAsString().equals("all")) {
            throw new IllegalArgumentException("存取物品时必须指定物品 ID，不能用 all");
        }
        if (name.equals("drophand") && checked.get("count").getAsInt() != 1 && checked.get("count").getAsInt() != 64) {
            throw new IllegalArgumentException("drophand 的 count 只接受 1 或 64");
        }
        return new AiAction(name, checked);
    }

    Set<AiMemory.Position> exploreExclusions() {
        return args.has("exclude") ? readExploreExclusions(args.get("exclude")) : Set.of();
    }

    AiAction withExploreExclusions(List<AiMemory.Position> points) {
        if (!name.equals("explore")) throw new IllegalStateException("只有 explore 支持排除站点");
        Set<AiMemory.Position> combined = new LinkedHashSet<>();
        for (var point : points.reversed()) {
            if (combined.size() >= MAX_EXPLORE_EXCLUSIONS) break;
            if (Math.abs((long) point.x()) <= 30_000_000 && Math.abs((long) point.z()) <= 30_000_000
                    && Math.abs((long) point.y()) <= 2048) combined.add(point);
        }
        for (var point : exploreExclusions()) {
            if (combined.size() >= MAX_EXPLORE_EXCLUSIONS) break;
            combined.add(point);
        }
        if (combined.isEmpty()) return this;
        JsonObject updated = args.deepCopy();
        updated.add("exclude", writeExploreExclusions(combined));
        return new AiAction(name, updated, exploreOrigin, huntTarget);
    }

    private static Set<AiMemory.Position> readExploreExclusions(JsonElement value) {
        if (!(value instanceof JsonArray entries) || entries.size() > MAX_EXPLORE_EXCLUSIONS) {
            throw new IllegalArgumentException("exclude 必须是最多 " + MAX_EXPLORE_EXCLUSIONS + " 个站点的数组");
        }
        Set<AiMemory.Position> points = new LinkedHashSet<>();
        for (var entry : entries) {
            if (!(entry instanceof JsonObject point) || !point.keySet().equals(Set.of("x", "y", "z"))) {
                throw new IllegalArgumentException("exclude 的每个站点必须包含 x/y/z");
            }
            points.add(new AiMemory.Position(exploreCoordinate(point.get("x"), 30_000_000),
                    exploreCoordinate(point.get("y"), 2048), exploreCoordinate(point.get("z"), 30_000_000)));
        }
        return points;
    }

    private static int exploreCoordinate(JsonElement value, int bound) {
        if (value instanceof JsonPrimitive number && number.isNumber()) {
            try {
                int coordinate = number.getAsBigDecimal().intValueExact();
                if (coordinate >= -bound && coordinate <= bound) return coordinate;
            } catch (ArithmeticException | NumberFormatException ignored) {
                // Reject fractional, non-finite and out-of-range values below.
            }
        }
        throw new IllegalArgumentException("exclude 的坐标必须是有效范围内的整数");
    }

    private static JsonArray writeExploreExclusions(Collection<AiMemory.Position> points) {
        JsonArray result = new JsonArray();
        for (var point : points) {
            JsonObject coordinates = new JsonObject();
            coordinates.addProperty("x", point.x());
            coordinates.addProperty("y", point.y());
            coordinates.addProperty("z", point.z());
            result.add(coordinates);
        }
        return result;
    }

    static String string(JsonElement el, String label) {
        if (el instanceof JsonPrimitive p && p.isString()) {
            return p.getAsString();
        }
        throw new IllegalArgumentException(label + " 必须是字符串");
    }

    // The native chat shortcuts use the very same validation as model actions.
    static AiAction nativeCommand(String text) {
        String[] tokens = text.strip().split("\\s+");
        if (tokens[0].length() < 2 || "@!#".indexOf(tokens[0].charAt(0)) < 0) return null;
        String name = tokens[0].substring(1).toLowerCase(java.util.Locale.ROOT);
        JsonObject args = new JsonObject();
        switch (name) {
            case "stop" -> requireLength(tokens, 1, 1);
            case "mine", "drop" -> {
                requireLength(tokens, 2, 3);
                args.addProperty(name.equals("mine") ? "block" : "item", tokens[1]);
                args.addProperty("count", tokens.length == 3 ? Integer.parseInt(tokens[2]) : 1);
            }
            case "drophand" -> {
                requireLength(tokens, 1, 2);
                args.addProperty("count", tokens.length == 1 ? 1 : switch (tokens[1]) {
                    case "all", "全部" -> 64;
                    default -> Integer.parseInt(tokens[1]);
                });
            }
            case "select" -> {
                requireLength(tokens, 2, 2);
                args.addProperty("slot", Integer.parseInt(tokens[1]));
            }
            case "move" -> {
                requireLength(tokens, 2, 3);
                args.addProperty("item", tokens[1]);
                args.addProperty("slot", tokens.length == 3 ? Integer.parseInt(tokens[2]) : 0);
            }
            default -> throw new IllegalArgumentException("未知快捷指令");
        }
        JsonObject object = new JsonObject();
        object.addProperty("name", name);
        object.add("args", args);
        return parse(object);
    }

    private static void requireLength(String[] tokens, int min, int max) {
        if (tokens.length < min || tokens.length > max) throw new IllegalArgumentException("快捷指令参数数量不对");
    }

    JsonObject toJson() {
        JsonObject result = new JsonObject();
        result.addProperty("name", name);
        result.add("args", args.deepCopy());
        return result;
    }

    String key() {
        JsonObject normalized = args.deepCopy();
        for (String field : new String[]{"block", "item"}) {
            String id = text(field);
            if (!id.isEmpty() && !id.equals("all") && !id.contains(":")) {
                normalized.addProperty(field, "minecraft:" + id);
            }
        }
        return name + normalized;
    }
    @Override public String toString() { return name; }

    private static Map.Entry<String, Skill> skill(String name, String description, Param... params) {
        return Map.entry(name, new Skill(description, params));
    }
    private static Param str(String key, Pattern pattern) { return new Param(key, pattern, false, false, false, false, 0, 0); }
    private static Param optional(String key, Pattern pattern) { return new Param(key, pattern, true, false, false, false, 0, 0); }
    private static Param alias(String key, boolean optional) { return new Param(key, null, optional, false, false, true, 0, 0); }

    /** 允许字符串或 JSON 数组/对象，统一存成字符串。 */
    private static Param raw(String key, boolean optional) { return new Param(key, null, optional, false, false, false, 0, 0, true); }
    private static Param optionalFlag(String key) { return new Param(key, null, true, true, false, false, 0, 0); }
    private static Param num(String key, double min, double max) { return new Param(key, null, false, false, false, false, min, max); }
    private static Param integer(String key, int min, int max) { return new Param(key, null, false, false, true, false, min, max); }
    private static Param optionalInteger(String key, int min, int max) { return new Param(key, null, true, false, true, false, min, max); }
    private static Param exploreExclusionsParam() { return new Param("exclude", null, true, false, false, false, 0, 0); }
    private record Skill(String description, Param[] params) {}
    private record Param(String key, Pattern pattern, boolean optional, boolean flag, boolean integer, boolean alias,
                         double min, double max, boolean raw) {
        Param(String key, Pattern pattern, boolean optional, boolean flag, boolean integer, boolean alias,
              double min, double max) {
            this(key, pattern, optional, flag, integer, alias, min, max, false);
        }
        boolean location() { return alias || key.equals("x") || key.equals("y") || key.equals("z"); }
        boolean exploreExclusions() { return key.equals("exclude"); }
        String doc() {
            if (exploreExclusions()) return "exclude?:[{x:整数,y:整数,z:整数}]（最多 " + MAX_EXPLORE_EXCLUSIONS + " 项）";
            String type = flag ? "布尔值" : pattern != null || alias ? "字符串" : (integer ? "整数[" : "数字[") + min + "~" + max + "]";
            return key + (optional ? "?:" : ":") + type;
        }
    }
}
