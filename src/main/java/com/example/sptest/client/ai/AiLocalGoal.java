package com.example.sptest.client.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Whole-request grammars for the local fast paths. Anything outside these forms stays with the legacy planner. */
final class AiLocalGoal {
    private static final int LIMIT = 100;
    private static final String ZH_PLEASE = "(?:(?:请你?|麻烦你?)\\s*)?(?:(?:帮我|给我)\\s*)?";
    private static final String EN_PLEASE = "(?:please\\s+)?";
    private static final String ZH_NUMBER = "(?:[零〇一二两三四五六七八九]|[一二三四五六七八九]?十[一二三四五六七八九]?"
            + "|[一二两三四五六七八九]百(?:[零〇][一二三四五六七八九]|[一二三四五六七八九]十[一二三四五六七八九]?)?)";
    private static final String NUMBER = "(?:[0-9]+|" + ZH_NUMBER + ")";
    private static final String ZH_EXPLORE = "(?:先\\s*)?(?:去\\s*)?(?:探索|探查|勘察)";
    private static final String ZH_REPORT = "(?:(?:(?:[,、。;]\\s*)?(?:然后|之后|接着|最后|再|并且?|(?:探索)?完(?:成)?后)\\s*[,、]?\\s*|[,、。;]\\s*)"
            + "(?:汇报|总结|报告|告诉我)(?:一下)?\\s*(?:你(?:的)?)?(?:有什么发现|发现了?什么|看到了?什么|(?:探索)?(?:发现|结果)))?";
    private static final String EN_REPORT = "(?:\\s*(?:(?:[,;]\\s*)?(?:and then|and|then)\\s+|[,;]\\s*)"
            + "(?:report (?:back (?:with |on )?)?(?:your findings|the results|what you (?:found|find|saw|see))"
            + "|tell me what you (?:found|find|saw|see)))?";
    private static final Pattern EXPLORE_ZH = Pattern.compile(ZH_PLEASE + ZH_EXPLORE
            + "\\s*(?:附近\\s*|周围\\s*)?(?:(?:至少|起码)\\s*)?(?<count>" + NUMBER + ")\\s*"
            + "(?:步|(?:[个处]\\s*)?(?:(?:全?新(?:的)?|不同(?:的)?)\\s*)?(?:视点|站点|观察点|地点))\\s*" + ZH_REPORT);
    private static final Pattern EXPLORE_EN = Pattern.compile(EN_PLEASE + "explore\\s+(?:at least\\s+)?(?<count>[0-9]+)\\s+"
            + "(?:steps?|(?:(?:new|different|distinct)\\s+)?(?:viewpoints?|vantage points?|waypoints?|locations?))" + EN_REPORT);
    private static final Pattern OPEN_EXPLORE = Pattern.compile("(?:" + ZH_PLEASE + ZH_EXPLORE
            + "(?:\\s*(?:一下|一会儿?|附近|周围|四周|附近的区域|周围的区域|一下附近|一下周围|一下四周))?\\s*" + ZH_REPORT
            + "|" + EN_PLEASE + "explore(?:\\s+(?:around(?: here)?|nearby|the (?:local|surrounding) area))?" + EN_REPORT + ")");

    private static final Pattern HUNT_ZH = Pattern.compile(ZH_PLEASE + "(?:去\\s*)?(?:击杀|杀死|杀掉|杀|打死|消灭)\\s*"
            + "(?:(?<targets>" + NUMBER + ")\\s*只\\s*)?(?<mob>[\\p{IsHan}]+|(?:minecraft:)?[a-z][a-z0-9_]*)"
            + "(?:\\s*[,;]\\s*(?:(?:找|搜索|搜寻)(?:的话|时)\\s*)?(?:最多|至多)\\s*(?:找|搜索|搜寻)?\\s*"
            + "(?<steps>" + NUMBER + ")\\s*步)?");
    private static final Pattern HUNT_EN = Pattern.compile(EN_PLEASE + "(?:kill|slay)\\s+"
            + "(?:(?<targets>[0-9]+|a|an|one)\\s+)?(?<mob>(?:minecraft:)?[a-z][a-z0-9_ ]*?)"
            + "(?:(?:\\s*[,;]\\s*(?:if needed,?\\s*)?search (?:for )?up to\\s+|\\s+with up to\\s+)"
            + "(?<steps>[0-9]+)\\s+(?:search\\s+)?steps?)?");
    private static final Map<String, Mob> HOSTILES = hostiles();

    private static final Pattern LEAD_STAGE = Pattern.compile("^(?:先\\s*[,、:]?\\s*|first(?:\\s*[, :]\\s*|\\s+))");
    private static final Pattern NEXT_STAGE = Pattern.compile("\\s*(?:(?:[,、;。]\\s*)?(?:然后|接着|随后|之后|再)\\s*[,、:]?\\s*"
            + "|(?:[,;.]\\s*)?\\b(?:and then|then|after that|next)\\b\\s*[:,]?\\s*|[,、;。](?!\\s*[+-]?[0-9])\\s*)");
    private static final String COORD_SEPARATOR = "(?:\\s*,\\s*|\\s+)";
    private static final String TRIPLE = "[+-]?[0-9]+" + COORD_SEPARATOR + "[+-]?[0-9]+" + COORD_SEPARATOR + "[+-]?[0-9]+";
    private static final Pattern GOTO = Pattern.compile("(?:" + ZH_PLEASE + "(?:走到|走去|前往|移动到|去|到)\\s*(?:坐标\\s*:?\\s*)?"
            + "|" + EN_PLEASE + "(?:goto|go to|walk to|move to)\\s+(?:coordinates?\\s*:?\\s*)?)"
            + "(?:\\(\\s*(?<wrapped>" + TRIPLE + ")\\s*\\)|(?<bare>" + TRIPLE + "))");
    private static final Pattern LOOK = Pattern.compile("(?:" + ZH_PLEASE
            + "(?:(?:向|朝|往)(?:正)?(?<zhDirection>[东西南北上下左右])(?:方|边)?(?:看(?:看|一下)?|转(?:头|身)?)"
            + "|(?:看看|看一下|观察)(?:周围|四周|附近)|转头看看|环顾(?:一下)?(?:四周)?|抬头|低头)"
            + "|" + EN_PLEASE + "(?:(?:look|turn)\\s+(?<enDirection>north|east|south|west)|look\\s+(?:around|up|down|left|right)"
            + "|turn\\s+(?:left|right)))");
    private static final Pattern WAIT = Pattern.compile("(?:" + ZH_PLEASE
            + "(?:原地\\s*)?(?:等待|等|停留)\\s*(?:一下|(?:一小?|小)?会儿?|(?<zhTime>" + NUMBER + ")\\s*(?<zhUnit>秒钟?|刻|ticks?))"
            + "|" + EN_PLEASE + "wait(?:\\s+(?:here|a moment|a bit|(?:for\\s+)?(?<enTime>[0-9]+)\\s+(?<enUnit>ticks?|seconds?)))?)");
    private static final Set<String> YES = Set.of("同意", "同意搜索", "同意继续搜索", "确认搜索", "允许搜索", "开始搜索", "继续搜索",
            "可以搜索", "可以开始搜索", "可以", "好的", "好", "是", "yes", "yes, search", "yes, please search", "search", "start searching");
    private static final Set<String> NO = Set.of("拒绝", "拒绝搜索", "不同意", "不同意搜索", "不要搜索", "不用搜索", "不搜索", "不搜", "别搜",
            "不必搜索", "取消搜索", "不", "不行", "不用了", "no", "no, don't search", "no, do not search", "don't search", "do not search");

    private AiLocalGoal() {}

    record PvE(String canonicalType, String label, int targetCount, int searchSteps) {}
    private record Mob(String canonicalType, String label) {}
    private record Batch(List<String> order, List<AiMemory.Position> coordinates,
                         Map<Integer, Integer> waits, Map<Integer, Double> yaws) {}

    static int explicitExploreCount(String raw) {
        return exploreCount(normalize(raw));
    }

    private static int exploreCount(String text) {
        for (Pattern pattern : List.of(EXPLORE_ZH, EXPLORE_EN)) {
            var matcher = pattern.matcher(text);
            if (matcher.matches()) return number(matcher.group("count"));
        }
        return 0;
    }

    static PvE parsePve(String raw) {
        String text = normalize(raw);
        for (Pattern pattern : List.of(HUNT_ZH, HUNT_EN)) {
            var matcher = pattern.matcher(text);
            if (!matcher.matches()) continue;
            Mob mob = HOSTILES.get(matcher.group("mob"));
            if (mob == null) continue;
            String targets = matcher.group("targets"), steps = matcher.group("steps");
            int targetCount = targets == null || Set.of("a", "an", "one").contains(targets) ? 1 : number(targets);
            int searchSteps = steps == null ? 40 : number(steps);
            if (bounded(targetCount, LIMIT) && bounded(searchSteps, LIMIT)) {
                return new PvE(mob.canonicalType(), mob.label(), targetCount, searchSteps);
            }
        }
        return null;
    }

    static boolean confirmsSearch(String raw) {
        return YES.contains(normalize(raw));
    }

    static boolean refusesSearch(String raw) {
        return NO.contains(normalize(raw));
    }

    static boolean batchIntent(String raw) {
        return batch(raw) != null;
    }

    static List<String> batchOrder(String raw) {
        Batch batch = batch(raw);
        return batch == null ? List.of() : batch.order();
    }

    static List<AiMemory.Position> batchCoordinates(String raw) {
        Batch batch = batch(raw);
        return batch == null ? List.of() : batch.coordinates();
    }

    static int batchWaitTicks(String raw, int index) {
        Batch batch = batch(raw);
        return batch == null ? 0 : batch.waits().getOrDefault(index, 0);
    }

    static Double batchLookYaw(String raw, int index) {
        Batch batch = batch(raw);
        return batch == null ? null : batch.yaws().get(index);
    }

    private static Batch batch(String raw) {
        String text = normalize(raw);
        int count = exploreCount(text);
        if (count != 0) return count <= LIMIT ? new Batch(Collections.nCopies(count, "explore"), List.of(), Map.of(), Map.of()) : null;
        if (OPEN_EXPLORE.matcher(text).matches()) return new Batch(List.of(), List.of(), Map.of(), Map.of());
        String[] stages = NEXT_STAGE.split(LEAD_STAGE.matcher(text).replaceFirst(""), -1);
        if (stages.length < 2 || stages.length > LIMIT) return null;

        var order = new ArrayList<String>();
        var coordinates = new ArrayList<AiMemory.Position>();
        var waits = new HashMap<Integer, Integer>();
        var yaws = new HashMap<Integer, Double>();
        for (String stage : stages) {
            if (order.size() == LIMIT) return null;
            stage = stage.strip();
            var go = GOTO.matcher(stage);
            var look = LOOK.matcher(stage);
            if (go.matches()) {
                String triple = go.group("wrapped") != null ? go.group("wrapped") : go.group("bare");
                AiMemory.Position destination = position(triple);
                if (destination == null) return null;
                coordinates.add(destination);
                order.add("goto");
            } else if (look.matches()) {
                String direction = look.group("zhDirection") != null ? look.group("zhDirection") : look.group("enDirection");
                Double yaw = direction == null ? null : switch (direction) {
                    case "北", "north" -> 180.0;
                    case "东", "east" -> -90.0;
                    case "南", "south" -> 0.0;
                    case "西", "west" -> 90.0;
                    default -> null;
                };
                if (yaw != null) yaws.put(order.size(), yaw);
                order.add("look");
            } else {
                int wait = waitTicks(stage);
                if (wait >= 0) {
                    if (wait > 0) waits.put(order.size(), wait);
                    order.add("wait");
                    continue;
                }
                int visits = exploreCount(stage);
                if (visits == 0 && OPEN_EXPLORE.matcher(stage).matches()) visits = 1;
                if (!bounded(visits, LIMIT - order.size())) return null;
                order.addAll(Collections.nCopies(visits, "explore"));
            }
        }
        return new Batch(List.copyOf(order), List.copyOf(coordinates), Map.copyOf(waits), Map.copyOf(yaws));
    }

    private static AiMemory.Position position(String triple) {
        String[] parts = triple.split(COORD_SEPARATOR);
        try {
            int x = Integer.parseInt(parts[0]), y = Integer.parseInt(parts[1]), z = Integer.parseInt(parts[2]);
            return Math.abs((long) x) <= 30_000_000 && Math.abs((long) y) <= 2048 && Math.abs((long) z) <= 30_000_000
                    ? new AiMemory.Position(x, y, z) : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static int waitTicks(String stage) {
        var wait = WAIT.matcher(stage);
        if (!wait.matches()) return -1;
        String duration = wait.group("zhTime") != null ? wait.group("zhTime") : wait.group("enTime");
        if (duration == null) return 0;
        String unit = wait.group("zhUnit") != null ? wait.group("zhUnit") : wait.group("enUnit");
        int ticksPerUnit = unit.startsWith("秒") || unit.startsWith("second") ? 20 : 1;
        int value = number(duration);
        return bounded(value, LIMIT / ticksPerUnit) ? value * ticksPerUnit : -1;
    }

    private static boolean bounded(int value, int max) {
        return value > 0 && value <= max;
    }

    private static int number(String value) {
        if (value.charAt(0) >= '0' && value.charAt(0) <= '9') {
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException ex) {
                return Integer.MAX_VALUE; // Still report an explicitly oversized exploration request.
            }
        }
        int total = 0, digit = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '十' || c == '百') total += (digit == 0 ? 1 : digit) * (c == '十' ? 10 : 100);
            digit = switch (c) {
                case '两' -> 2;
                default -> Math.max(0, "零一二三四五六七八九".indexOf(c));
            };
        }
        return total + digit;
    }

    private static String normalize(String raw) {
        if (raw == null || raw.length() > 512) return "";
        var text = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isISOControl(c) || c == '\u2028' || c == '\u2029') return "";
            // Fold width, not arbitrary compatibility characters (which could silently turn into coordinates).
            text.append(c >= '！' && c <= '～' ? (char) (c - 0xFEE0) : c == '　' ? ' ' : c);
        }
        String value = text.toString().strip().toLowerCase(Locale.ROOT).replace('’', '\'');
        if (value.endsWith("。") || value.endsWith(".") || value.endsWith("!")) {
            value = value.substring(0, value.length() - 1).stripTrailing();
        }
        return value;
    }

    private static Map<String, Mob> hostiles() {
        var known = new HashMap<String, Mob>();
        addMob(known, "zombie", "僵尸", "zombies");
        addMob(known, "husk", "尸壳", "husks");
        addMob(known, "drowned", "溺尸");
        addMob(known, "zombie_villager", "僵尸村民", "zombie villagers");
        addMob(known, "skeleton", "骷髅", "skeletons");
        addMob(known, "stray", "流浪者", "strays");
        addMob(known, "bogged", "沼骸");
        addMob(known, "wither_skeleton", "凋灵骷髅", "wither skeletons");
        addMob(known, "creeper", "苦力怕", "creepers", "爬行者");
        addMob(known, "cave_spider", "洞穴蜘蛛", "cave spiders");
        addMob(known, "witch", "女巫", "witches");
        addMob(known, "slime", "史莱姆", "slimes");
        addMob(known, "magma_cube", "岩浆怪", "magma cubes");
        addMob(known, "blaze", "烈焰人", "blazes");
        addMob(known, "ghast", "恶魂", "ghasts");
        addMob(known, "silverfish", "蠹虫");
        addMob(known, "endermite", "末影螨", "endermites");
        addMob(known, "phantom", "幻翼", "phantoms");
        addMob(known, "guardian", "守卫者", "guardians");
        addMob(known, "elder_guardian", "远古守卫者", "elder guardians");
        addMob(known, "shulker", "潜影贝", "shulkers");
        addMob(known, "pillager", "掠夺者", "pillagers");
        addMob(known, "vindicator", "卫道士", "vindicators");
        addMob(known, "evoker", "唤魔者", "evokers");
        addMob(known, "ravager", "劫掠兽", "ravagers");
        addMob(known, "vex", "恼鬼", "vexes");
        addMob(known, "hoglin", "疣猪兽", "hoglins");
        addMob(known, "zoglin", "僵尸疣猪兽", "zoglins");
        addMob(known, "piglin_brute", "猪灵蛮兵", "piglin brutes");
        addMob(known, "breeze", "旋风人", "breezes");
        return Map.copyOf(known);
    }

    private static void addMob(Map<String, Mob> known, String id, String label, String... aliases) {
        var mob = new Mob("minecraft:" + id, label);
        known.put(mob.canonicalType(), mob);
        known.put(id, mob);
        known.put(id.replace('_', ' '), mob);
        known.put(label, mob);
        for (String alias : aliases) known.put(alias, mob);
    }
}
