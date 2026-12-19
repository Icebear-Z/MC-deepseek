package com.example.sptest.client.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_2404;
import net.minecraft.class_2818;
import net.minecraft.class_638;
import net.minecraft.class_7923;

/** Bounded block surveys of the alt's already loaded chunks. */
final class AiScanner {
    static final int RADIUS = 24;
    static final int HEIGHT = 8;
    private static final int LIMIT = 18;
    private static final int NEAR_RADIUS = 7;
    private static final int NEAR_HEIGHT = 4;
    private static final int NEAR_LIMIT = 12;
    private static final class_2350[] FACES = class_2350.values();
    private static final String[] DIRECTIONS = {"南", "西南", "西", "西北", "北", "东北", "东", "东南"};
    private static final Set<String> WORKSTATIONS = Set.of("crafting_table", "furnace", "blast_furnace", "smoker",
            "stonecutter", "anvil", "chipped_anvil", "damaged_anvil", "grindstone", "cartography_table",
            "smithing_table", "fletching_table", "loom", "lectern", "brewing_stand", "enchanting_table", "beacon", "bell", "composter");
    private static final Set<String> CROPS = Set.of("wheat", "carrots", "potatoes", "beetroots", "nether_wart",
            "sugar_cane", "bamboo", "pumpkin", "melon", "cocoa", "sweet_berry_bush");

    record Kind(String category, String id, String name, int priority) {}
    private record Hit(Kind kind, int x, int y, int z, int d2) {}

    static JsonObject landmarks(class_638 world, int px, int py, int pz) {
        Map<class_2248, Kind> kinds = new HashMap<>();
        class_2338.class_2339 pos = new class_2338.class_2339();
        return survey(px, py, pz, (cx, cz) -> {
            class_2818 chunk = world.method_2935().method_12126(cx, cz, false);
            if (chunk == null) return null;
            return (x, y, z) -> {
                var state = chunk.method_8320(pos.method_10103(x, y, z));
                if (state.method_26215()) return null;
                class_2248 block = state.method_26204();
                if (!kinds.containsKey(block)) {
                    var id = class_7923.field_41175.method_10221(block);
                    Kind kind = kind(id.method_12832(), id.toString(), block.method_9518().getString());
                    if (kind == null && state.method_31709()) {
                        kind = new Kind("设施", id.toString(), block.method_9518().getString(), 3);
                    }
                    kinds.put(block, kind);
                }
                return kinds.get(block);
            };
        });
    }

    private record Candidate(int x, int y, int z, class_2350 face, double d2) {}

    /** One nearest exposed example per block ID, independent of the landmark budget. */
    static JsonObject nearby(class_638 world, double x, double y, double z) {
        int px = (int)Math.floor(x), py = (int)Math.floor(y), pz = (int)Math.floor(z);
        int lowY = Math.max(py - NEAR_HEIGHT, world.method_31607());
        int highY = Math.min(py + NEAR_HEIGHT, world.method_31600());
        Map<class_2248, Candidate> nearest = new HashMap<>();
        var pos = new class_2338.class_2339();
        var adjacent = new class_2338.class_2339();
        boolean partial = false;
        for (int bx = px - NEAR_RADIUS; bx <= px + NEAR_RADIUS; bx++) {
            for (int bz = pz - NEAR_RADIUS; bz <= pz + NEAR_RADIUS; bz++) {
                if (square(bx - px) + square(bz - pz) > square(NEAR_RADIUS)) continue;
                var chunk = world.method_2935().method_12126(bx >> 4, bz >> 4, false);
                if (chunk == null) {
                    partial = true;
                    continue;
                }
                double dx = bx + 0.5 - x, dz = bz + 0.5 - z;
                for (int by = lowY; by <= highY; by++) {
                    var state = chunk.method_8320(pos.method_10103(bx, by, bz));
                    if (state.method_26215() || state.method_26204() instanceof class_2404) continue;
                    var block = state.method_26204();
                    double dy = by + 0.5 - y;
                    double d2 = dx * dx + dy * dy + dz * dz;
                    Candidate old = nearest.get(block);
                    if (old != null && old.d2 <= d2) continue;
                    class_2350 face = null;
                    double faceD2 = Double.POSITIVE_INFINITY;
                    for (class_2350 side : FACES) {
                        int ax = bx + side.method_10148(), ay = by + side.method_10164(), az = bz + side.method_10165();
                        if (world.method_31601(ay)) continue;
                        double sideD2 = d2 + dx * (ax - bx) + dy * (ay - by) + dz * (az - bz) + 0.25;
                        if (sideD2 >= faceD2) continue;
                        var other = ((ax >> 4) == (bx >> 4) && (az >> 4) == (bz >> 4)) ? chunk
                                : world.method_2935().method_12126(ax >> 4, az >> 4, false);
                        if (other != null && other.method_8320(adjacent.method_10103(ax, ay, az)).method_26215()) {
                            face = side;
                            faceD2 = sideD2;
                        }
                    }
                    if (face != null) nearest.put(block, new Candidate(bx, by, bz, face, d2));
                }
            }
        }
        JsonArray list = new JsonArray();
        nearest.entrySet().stream().sorted(Comparator.comparingDouble((Map.Entry<class_2248, Candidate> e) -> e.getValue().d2)
                        .thenComparing(e -> class_7923.field_41175.method_10221(e.getKey()).toString()))
                .limit(NEAR_LIMIT).forEach(e -> {
                    var hit = e.getValue();
                    JsonObject entry = new JsonObject();
                    entry.addProperty("方块", class_7923.field_41175.method_10221(e.getKey()).toString());
                    entry.add("xyz", blockCoordinates(hit.x, hit.y, hit.z));
                    entry.addProperty("高度差", hit.y - py);
                    entry.addProperty("裸露面", hit.face.method_10151());
                    entry.addProperty("face", hit.face.method_10146());
                    list.add(entry);
                });
        JsonObject result = new JsonObject();
        result.addProperty("水平半径", NEAR_RADIUS);
        result.addProperty("上下各", NEAR_HEIGHT);
        result.addProperty("仅列每种最近的裸露方块，仍可能隔墙", true);
        result.addProperty("范围内有未加载区块", partial);
        result.addProperty("列表已截取", nearest.size() > NEAR_LIMIT);
        result.add("候选", list);
        return result;
    }

    static JsonArray blockCoordinates(int x, int y, int z) {
        JsonArray coords = new JsonArray();
        coords.add(x);
        coords.add(y);
        coords.add(z);
        return coords;
    }

    @FunctionalInterface
    interface ChunkLookup { BlockLookup get(int chunkX, int chunkZ); }
    @FunctionalInterface
    interface BlockLookup { Kind get(int x, int y, int z); }

    static JsonObject survey(int px, int py, int pz, ChunkLookup lookup) {
        Map<String, Hit> nearest = new HashMap<>();
        int missing = 0;
        for (int cx = (px - RADIUS) >> 4; cx <= (px + RADIUS) >> 4; cx++) {
            int minX = Math.max(px - RADIUS, cx << 4);
            int maxX = Math.min(px + RADIUS, (cx << 4) + 15);
            for (int cz = (pz - RADIUS) >> 4; cz <= (pz + RADIUS) >> 4; cz++) {
                int minZ = Math.max(pz - RADIUS, cz << 4);
                int maxZ = Math.min(pz + RADIUS, (cz << 4) + 15);
                if (square(Math.clamp(px, minX, maxX) - px) + square(Math.clamp(pz, minZ, maxZ) - pz) > square(RADIUS)) continue;
                BlockLookup chunk = lookup.get(cx, cz);
                if (chunk == null) {
                    missing++;
                    continue;
                }
                for (int x = minX; x <= maxX; x++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        int horizontal = square(x - px) + square(z - pz);
                        if (horizontal > square(RADIUS)) continue;
                        for (int y = py - HEIGHT; y <= py + HEIGHT; y++) {
                            Kind kind = chunk.get(x, y, z);
                            if (kind == null) continue;
                            int d2 = horizontal + square(y - py);
                            Hit old = nearest.get(kind.id);
                            if (old == null || d2 < old.d2) nearest.put(kind.id, new Hit(kind, x, y, z, d2));
                        }
                    }
                }
            }
        }
        JsonArray list = new JsonArray();
        nearest.values().stream().sorted(Comparator.comparingInt((Hit hit) -> hit.kind.priority)
                        .thenComparingInt(Hit::d2).thenComparing(hit -> hit.kind.id)).limit(LIMIT).forEach(hit -> {
                    JsonObject obj = new JsonObject();
                    obj.addProperty("类别", hit.kind.category);
                    obj.addProperty("方块", hit.kind.id);
                    if (!hit.kind.name.isBlank()) obj.addProperty("名称", hit.kind.name);
                    locate(obj, hit.x, hit.y, hit.z, hit.x - px, hit.y - py, hit.z - pz);
                    list.add(obj);
                });
        JsonObject result = new JsonObject();
        result.addProperty("水平半径", RADIUS);
        result.addProperty("上下各", HEIGHT);
        result.addProperty("范围内未加载区块数", missing);
        result.addProperty("仅列每种最近一个，可能隔墙", true);
        result.addProperty("列表已截取", nearest.size() > LIMIT);
        result.add("地标", list);
        return result;
    }

    static Kind kind(String path, String id, String name) {
        String value = path.toLowerCase(Locale.ROOT);
        if (value.contains("chest") || value.contains("barrel") || value.contains("shulker_box")
                || value.equals("hopper") || value.equals("dispenser") || value.equals("dropper") || value.equals("decorated_pot")) {
            return new Kind("容器", id, name, 0);
        }
        if (WORKSTATIONS.contains(value) || value.endsWith("_table")) return new Kind("工作站", id, name, 1);
        if (CROPS.contains(value)) return new Kind("作物", id, name, 2);
        if (value.equals("lava") || value.equals("water") || value.contains("portal") || value.equals("powder_snow")) {
            return new Kind("液体或特殊地形", id, name, 2);
        }
        if (value.endsWith("_bed") || value.endsWith("_door") || value.endsWith("_fence_gate")
                || value.endsWith("_sign") || value.equals("ladder") || value.equals("spawner")) {
            return new Kind("设施", id, name, 3);
        }
        if (value.endsWith("_log") || value.endsWith("_stem") || value.endsWith("_leaves") || value.endsWith("_sapling")) {
            return new Kind("植被", id, name, 4);
        }
        return null;
    }

    @FunctionalInterface
    interface LoadedChunk { boolean test(int chunkX, int chunkZ); }

    static double loadedRayLength(double x, double z, double dx, double dz, double range, LoadedChunk loaded) {
        int cx = (int)Math.floor(x) >> 4, cz = (int)Math.floor(z) >> 4;
        int stepX = Double.compare(dx, 0), stepZ = Double.compare(dz, 0);
        double edgeX = dx == 0 ? Double.POSITIVE_INFINITY : (((cx + (stepX > 0 ? 1 : 0)) << 4) - x) / dx;
        double edgeZ = dz == 0 ? Double.POSITIVE_INFINITY : (((cz + (stepZ > 0 ? 1 : 0)) << 4) - z) / dz;
        double entered = 0;
        while (loaded.test(cx, cz)) {
            entered = Math.min(edgeX, edgeZ);
            if (entered > range) return range;
            if (entered == edgeX) {
                cx += stepX;
                edgeX += 16 / Math.abs(dx);
            }
            if (entered == edgeZ) {
                cz += stepZ;
                edgeZ += 16 / Math.abs(dz);
            }
        }
        return Math.max(0, entered - 0.0001);
    }

    static String direction(double dx, double dz) {
        if (Math.hypot(dx, dz) < 0.5) return "同一水平位置";
        return DIRECTIONS[Math.floorMod((int) Math.round(Math.atan2(-dx, dz) / (Math.PI / 4)), 8)];
    }

    static void locate(JsonObject obj, double x, double y, double z, double dx, double dy, double dz) {
        JsonArray coords = new JsonArray();
        coords.add(round(x));
        coords.add(round(y));
        coords.add(round(z));
        obj.add("xyz", coords);
        obj.addProperty("方位", direction(dx, dz));
        obj.addProperty("距离", round(Math.sqrt(dx * dx + dy * dy + dz * dz)));
        if (Math.abs(dy) >= 1) obj.addProperty("高度差", round(dy));
    }

    static double round(double n) { return Math.round(n * 10.0) / 10.0; }
    private static int square(int n) { return n * n; }
}
