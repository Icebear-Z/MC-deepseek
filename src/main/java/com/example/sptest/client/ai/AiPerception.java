package com.example.sptest.client.ai;

import com.example.sptest.client.alt.AltSession;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import net.minecraft.class_1297;
import net.minecraft.class_1308;
import net.minecraft.class_1309;
import net.minecraft.class_1542;
import net.minecraft.class_1569;
import net.minecraft.class_1657;
import net.minecraft.class_1922;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_3611;
import net.minecraft.class_3959;
import net.minecraft.class_3965;
import net.minecraft.class_638;
import net.minecraft.class_7923;

/** A fresh observation of what is loaded in the alt's world. */
final class AiPerception {
    static final double ENTITY_RADIUS = 32;
    private static final int RAY_RANGE = 16;
    private static final double FOREGROUND_POSITION_TOLERANCE = 0.75;
    private static final RayHit RAY_MISS = new RayHit(null, null, false);
    private static final RayHit RAY_UNLOADED = new RayHit(null, null, true);

    static JsonObject observe(AltSession session, String speaker, String query, boolean verifiedOwner) {
        JsonObject root = new JsonObject();
        var player = session.getPlayer();
        var world = session.getWorld();
        if (player == null || world == null) {
            root.addProperty("状态", "尚未进入世界");
            return root;
        }
        double x = player.method_23317(), y = player.method_23318(), z = player.method_23321();
        int px = floor(x), py = floor(y), pz = floor(z);
        float yaw = player.method_36454();
        JsonObject me = new JsonObject();
        me.addProperty("玩家", session.getName());
        me.addProperty("维度", world.method_27983().method_29177().toString());
        me.addProperty("血量", session.getHealth());
        me.addProperty("饥饿", session.getFood());
        me.addProperty("朝向", AiScanner.direction(-Math.sin(Math.toRadians(yaw)), Math.cos(Math.toRadians(yaw))));
        JsonArray coords = new JsonArray();
        coords.add(AiScanner.round(x));
        coords.add(AiScanner.round(y));
        coords.add(AiScanner.round(z));
        me.add("xyz", coords);
        var held = player.method_6047();
        me.addProperty("主手", held.method_7960() ? "空手" : label(held.method_63693().getString()));
        JsonArray pack = new JsonArray();
        session.inventoryWithNames().forEach(s -> pack.add(label(s)));
        me.add("背包", pack);
        root.add("自身", me);
        root.add("地标扫描", AiScanner.landmarks(world, px, py, pz));
        if (verifiedOwner) addOwnerMemory(root, session, speaker, query);
        root.add("附近方块", AiScanner.nearby(world, x, y, z));
        root.add("实体扫描", entities(world, player, speaker));
        root.add("发言者", senderFocus(world, player, speaker));

        View view = currentView(player);
        root.add("准星", crosshair(world, player, view, blockRay(world, player, view)));
        JsonObject panorama = new JsonObject();
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            double dx = -Math.sin(angle), dz = Math.cos(angle);
            var hit = ray(world, player, view.eye, new class_243(dx, -0.25, dz).method_1029(), RAY_RANGE, true);
            panorama.add(AiScanner.direction(dx, dz), describeHit(world, view.eye, hit));
        }
        root.add("八方地面与遮挡", panorama);
        class_2338 ground = new class_2338(px, floor(y - 0.1), pz);
        root.addProperty("脚下", loaded(world, px, pz) ? blockId(world, ground) : "区块未加载");
        return root;
    }

    static void removeOwnerMemory(JsonObject observation) {
        observation.remove("主人教过的话");
        observation.remove("已登记仓库");
        observation.remove("已确认家点");
        observation.remove("已记录家点");
        observation.remove("容器记忆");
    }

    static List<String> warehouseAliases(JsonObject observation) {
        if (!(observation.get("已登记仓库") instanceof JsonArray entries)) return List.of();
        List<String> aliases = new ArrayList<>();
        for (var value : entries) {
            if (value.isJsonObject() && value.getAsJsonObject().get("别名") instanceof com.google.gson.JsonPrimitive alias
                    && alias.isString() && AiMemory.validAlias(alias.getAsString())) aliases.add(alias.getAsString());
        }
        return List.copyOf(aliases);
    }

    private static void addOwnerMemory(JsonObject root, AltSession session, String speaker, String query) {
        AiMemory memory = AiMemory.get();
        var identity = new AiMemory.Identity(speaker, session.getName());
        JsonArray teachings = new JsonArray();
        if (AiMemory.safeTeachingText(query)) {
            for (var teaching : memory.teachings(identity, query, 3)) {
                JsonObject entry = new JsonObject();
                entry.addProperty("原话", teaching.text());
                entry.addProperty("记录时间", Instant.ofEpochMilli(teaching.time()).toString());
                teachings.add(entry);
            }
        }
        root.add("主人教过的话", teachings);
        String server = session.aiServerKey(), dimension = session.aiDimension();
        if (server == null || dimension == null) return;
        AiMemory.Scope scope;
        try {
            scope = new AiMemory.Scope(server, dimension);
        } catch (IllegalArgumentException ex) {
            return;
        }
        var snapshots = memory.serverContainers(identity, scope, query, 4);
        JsonArray containers = new JsonArray();
        for (var container : snapshots) {
            JsonObject entry = container.snapshot();
            entry.addProperty("维度", container.scope().dimension());
            if (!container.scope().equals(scope)) {
                entry.remove("xyz");
                entry.remove("另一半");
            }
            JsonArray contents = entry.getAsJsonArray("内容");
            if (contents != null && contents.size() > 12) {
                int remainder = contents.size() - 12;
                while (contents.size() > 12) contents.remove(contents.size() - 1);
                entry.addProperty("省略条目数", remainder);
            }
            containers.add(entry);
        }
        root.add("容器记忆", containers);
        var matchedWarehouses = new ArrayList<>(memory.serverWarehouses(identity, scope, query, 6));
        if (matchedWarehouses.size() < 6) {
            // A request for last time's chest can match its contents, even if it doesn't name the alias.
            for (var warehouse : memory.serverWarehouses(identity, scope, null, 16)) {
                if (matchedWarehouses.size() >= 6) break;
                if (!matchedWarehouses.contains(warehouse) && snapshots.stream().anyMatch(container ->
                        container.scope().equals(warehouse.scope()) && container.position().equals(warehouse.containerPosition()))) {
                    matchedWarehouses.add(warehouse);
                }
            }
        }
        JsonArray warehouses = new JsonArray();
        for (var warehouse : matchedWarehouses) {
            JsonObject entry = rememberedPlace(warehouse.scope(), warehouse.containerPosition(), warehouse.time());
            if (!warehouse.scope().equals(scope)) entry.remove("xyz");
            entry.addProperty("别名", warehouse.alias());
            entry.addProperty("有关联家点", warehouse.homeName() != null);
            if (warehouse.homeName() != null) {
                memory.home(identity, warehouse.scope(), warehouse.homeName()).ifPresent(home -> addHomeStatus(entry, home));
            }
            warehouses.add(entry);
        }
        root.add("已登记仓库", warehouses);
        JsonArray homes = new JsonArray();
        for (var home : memory.homes(identity, scope, 3)) {
            JsonObject entry = rememberedPlace(home.scope(), home.position(), home.time());
            addHomeStatus(entry, home);
            homes.add(entry);
        }
        root.add("已记录家点", homes);
    }

    private static void addHomeStatus(JsonObject entry, AiMemory.Home home) {
        entry.addProperty("家点状态", home.awaitingReturnVerification() ? "已发送设置命令，待验证" : "已确认");
    }

    private static JsonObject rememberedPlace(AiMemory.Scope scope, AiMemory.Position position, long time) {
        JsonObject entry = new JsonObject();
        entry.addProperty("维度", scope.dimension());
        entry.add("xyz", AiScanner.blockCoordinates(position.x(), position.y(), position.z()));
        entry.addProperty("记录时间", Instant.ofEpochMilli(time).toString());
        return entry;
    }

    /** Game-thread helper for AiSkills.look: cast after applying the new rotation, with no render interpolation. */
    static JsonObject currentCrosshair(AltSession session) {
        var player = session.getPlayer();
        var world = session.getWorld();
        if (player == null || world == null || player.method_73183() != world) return status("尚未进入世界");
        View view = currentView(player);
        return crosshair(world, player, view, blockRay(world, player, view));
    }

    private static JsonObject senderFocus(class_638 world, class_1657 bot, String speaker) {
        for (var sender : world.method_18456()) {
            if (sender == bot || !sender.method_5805() || sender.method_73183() != world
                    || !sender.method_7334().name().equalsIgnoreCase(speaker)) continue;
            double x = sender.method_23317(), y = sender.method_23318(), z = sender.method_23321();
            if (!loaded(world, floor(x), floor(z))) break;
            JsonObject focus = new JsonObject();
            focus.addProperty("玩家", label(sender.method_7334().name()));
            focus.add("xyz", coordinates(x, y, z));
            focus.add("附近方块", AiScanner.nearby(world, x, y, z));
            View view = currentView(sender);
            View foreground = verifiedForeground(world, sender, view);
            if (foreground != null) view = foreground;
            focus.addProperty("准星来源", foreground == null ? "小号世界追踪朝向" : "本机准星，经小号世界复核");
            focus.add("准星", crosshair(world, sender, view, blockRay(world, sender, view)));
            return focus;
        }
        return status("小号世界未追踪到发言者或区块未加载");
    }

    record LocalHostile(boolean available, class_1308 mob) {}

    static LocalHostile localHostile(AltSession session, String type) {
        return localHostile(session, type, Set.of());
    }

    static LocalHostile localHostile(AltSession session, String type, Set<class_1308> excluded) {
        return localHostile(session, type, excluded, null);
    }

    /** Client-thread observation of loaded entities, independent of the display list's caps. */
    static LocalHostile localHostile(AltSession session, String type, Set<class_1308> excluded,
                                     AiAction.ExploreOrigin origin) {
        var player = session.getPlayer();
        var world = session.getWorld();
        if (!session.isReady() || session.isAiTeleportPending() || player == null || world == null
                || player.method_73183() != world || !player.method_5805()) return new LocalHostile(false, null);
        double x = player.method_23317(), y = player.method_23318(), z = player.method_23321();
        if (!loaded(world, floor(x), floor(z)) || origin != null && (!origin.dimension().equals(session.aiDimension())
                || !AiStorageWalk.inExploreArea(x, z, origin.point()))) return new LocalHostile(false, null);

        class_1308 nearest = null;
        double nearestD2 = ENTITY_RADIUS * ENTITY_RADIUS;
        var bounds = new class_238(x - ENTITY_RADIUS, y - ENTITY_RADIUS, z - ENTITY_RADIUS,
                x + ENTITY_RADIUS, y + ENTITY_RADIUS, z + ENTITY_RADIUS);
        for (var entity : world.method_8333(player, bounds, e -> e instanceof class_1308 && e instanceof class_1569)) {
            var mob = (class_1308) entity;
            double d2 = mob.method_5649(x, y, z);
            double mx = mob.method_23317(), mz = mob.method_23321();
            if (!(d2 <= nearestD2) || !mob.method_5805() || mob.method_31481() || mob.method_7325()
                    || mob.method_73183() != world || world.method_8469(mob.method_5628()) != mob
                    || !loaded(world, floor(mx), floor(mz))
                    || origin != null && !AiStorageWalk.inExploreArea(mx, mz, origin.point())
                    // Entity.equals compares numeric IDs, so compare excluded client instances by reference.
                    || excluded.stream().anyMatch(tried -> tried == mob)
                    || !class_7923.field_41177.method_10221(mob.method_5864()).toString().equals(type)) continue;
            if (nearest == null || d2 < nearestD2 || mob.method_5628() < nearest.method_5628()) {
                nearest = mob;
                nearestD2 = d2;
            }
        }
        return new LocalHostile(true, nearest);
    }

    private record Entity(class_1297 value, double d2) {}

    private static JsonObject entities(class_638 world, class_1657 self, String speaker) {
        double x = self.method_23317(), y = self.method_23318(), z = self.method_23321();
        var players = new ArrayList<Entity>();
        var mobs = new ArrayList<Entity>();
        var items = new ArrayList<Entity>();
        var other = new ArrayList<Entity>();
        var bounds = new class_238(x - ENTITY_RADIUS, y - ENTITY_RADIUS, z - ENTITY_RADIUS,
                x + ENTITY_RADIUS, y + ENTITY_RADIUS, z + ENTITY_RADIUS);
        for (class_1297 e : world.method_8333(self, bounds, class_1297::method_5805)) {
            double d2 = e.method_5649(x, y, z);
            if (d2 > ENTITY_RADIUS * ENTITY_RADIUS || !loaded(world, floor(e.method_23317()), floor(e.method_23321()))) continue;
            if (e instanceof class_1657) players.add(new Entity(e, d2));
            else if (e instanceof class_1542 item) {
                if (!item.method_6983().method_7960()) items.add(new Entity(e, d2));
            } else if (e instanceof class_1309) mobs.add(new Entity(e, d2));
            else other.add(new Entity(e, d2));
        }
        Comparator<Entity> nearest = Comparator.comparingDouble(Entity::d2).thenComparingInt(e -> e.value.method_5628());
        players.sort(Comparator.comparing((Entity e) -> !((class_1657)e.value).method_7334().name().equalsIgnoreCase(speaker))
                .thenComparing(nearest));
        mobs.sort(nearest);
        items.sort(nearest);
        other.sort(nearest);
        JsonObject result = new JsonObject();
        result.addProperty("半径", ENTITY_RADIUS);
        result.addProperty("列表已截取", players.size() > 6 || mobs.size() > 8 || items.size() > 6 || other.size() > 4);
        result.add("玩家", describe(players, 6, x, y, z));
        result.add("生物", describe(mobs, 8, x, y, z));
        result.add("掉落物", describe(items, 6, x, y, z));
        result.add("其他实体", describe(other, 4, x, y, z));
        return result;
    }

    private static JsonArray describe(ArrayList<Entity> entities, int limit, double x, double y, double z) {
        JsonArray list = new JsonArray();
        for (int i = 0; i < Math.min(entities.size(), limit); i++) {
            class_1297 e = entities.get(i).value;
            JsonObject entry = new JsonObject();
            entry.addProperty("id", e.method_5628());
            entry.addProperty("种类", class_7923.field_41177.method_10221(e.method_5864()).toString());
            String name = e instanceof class_1657 player ? player.method_7334().name() : e.method_5477().getString();
            if (e instanceof class_1542 item) {
                var stack = item.method_6983();
                name = stack.method_7964().getString();
                entry.addProperty("物品", class_7923.field_41178.method_10221(stack.method_7909()).toString());
                entry.addProperty("数量", stack.method_7947());
            } else if (e instanceof class_1309) {
                entry.addProperty("怪物", e instanceof class_1569);
            }
            entry.addProperty("名称", label(name));
            double ex = e.method_23317(), ey = e.method_23318(), ez = e.method_23321();
            AiScanner.locate(entry, ex, ey, ez, ex - x, ey - y, ez - z);
            list.add(entry);
        }
        return list;
    }

    private record View(class_243 eye, class_243 direction) {}
    private record RayHit(class_3965 hit, class_3611 fluid, boolean unloaded) {}

    private static View currentView(class_1657 player) {
        // Entity.getRotationVector() in 1.21.11 calls getRotationVector(getPitch(), getYaw()).
        return new View(player.method_33571(), player.method_5720());
    }

    private static View verifiedForeground(class_638 world, class_1657 sender, View tracked) {
        var client = class_310.method_1551();
        var local = client.field_1724;
        var localWorld = client.field_1687;
        if (local == null || localWorld == null || client.method_1560() != local || local.method_73183() != localWorld
                || !local.method_5667().equals(sender.method_5667())
                || !world.method_27983().equals(localWorld.method_27983())
                || !(client.field_1765 instanceof class_3965 cached)
                || cached.method_17783() != class_239.class_240.field_1332) return null;
        View live = currentView(local);
        double maxD2 = FOREGROUND_POSITION_TOLERANCE * FOREGROUND_POSITION_TOLERANCE;
        if (!(local.method_5649(sender.method_23317(), sender.method_23318(), sender.method_23321()) <= maxD2)
                || !(live.eye.method_1025(tracked.eye) <= maxD2)) return null;
        View proposed = new View(tracked.eye, live.direction);
        // Reject stale render hits, and require the same block state, position and face in the alt's own ray.
        if (!sameBlockHit(cached, blockRay(localWorld, local, live).hit)
                || !sameBlockHit(cached, blockRay(world, sender, proposed).hit)) return null;
        class_2338 pos = cached.method_17777();
        return world.method_8320(pos) == localWorld.method_8320(pos) ? proposed : null;
    }

    private static boolean sameBlockHit(class_3965 expected, class_3965 actual) {
        return actual != null && expected.method_17777().equals(actual.method_17777())
                && expected.method_17780() == actual.method_17780();
    }

    private static RayHit blockRay(class_638 world, class_1657 player, View view) {
        return ray(world, player, view.eye, view.direction, player.method_55754(), false);
    }

    private static JsonObject crosshair(class_638 world, class_1657 player, View view, RayHit block) {
        JsonObject result = new JsonObject();
        result.add("方块命中", describeHit(world, view.eye, block));
        result.add("首个可见", describeHit(world, view.eye, ray(world, player, view.eye, view.direction, RAY_RANGE, true)));
        return result;
    }

    private static RayHit ray(class_638 world, class_1657 player, class_243 eye, class_243 direction,
                              double range, boolean includeFluids) {
        if (!loaded(world, floor(eye.field_1352), floor(eye.field_1350))) return RAY_UNLOADED;
        if (!(range > 0)) return RAY_MISS;
        class_243 end = eye.method_1019(direction.method_1021(range));
        var ctx = new class_3959(eye, end, class_3959.class_3960.field_17559,
                includeFluids ? class_3959.class_242.field_1347 : class_3959.class_242.field_1348, player);
        // Use vanilla's voxel traversal and per-voxel outline/fluid rule. Stop before reading any unloaded voxel.
        return class_1922.method_17744(eye, end, ctx, (context, pos) -> {
            var chunk = world.method_2935().method_12126(pos.method_10263() >> 4, pos.method_10260() >> 4, false);
            if (chunk == null) return RAY_UNLOADED;
            var state = chunk.method_8320(pos);
            var outline = world.method_17745(eye, end, pos, context.method_17748(state, world, pos), state);
            if (includeFluids) {
                var fluid = state.method_26227();
                if (!fluid.method_15769()) {
                    var fluidHit = context.method_17749(fluid, world, pos).method_1092(eye, end, pos);
                    if (fluidHit != null && (outline == null
                            || eye.method_1025(fluidHit.method_17784()) < eye.method_1025(outline.method_17784()))) {
                        return new RayHit(fluidHit, fluid.method_15772(), false);
                    }
                }
            }
            return outline == null ? null : new RayHit(outline, null, false);
        }, context -> RAY_MISS);
    }

    private static JsonObject describeHit(class_638 world, class_243 eye, RayHit ray) {
        if (ray.hit == null) return status(ray.unloaded ? "区块未加载，后方未知" : "范围内无命中");
        var hit = ray.hit;
        class_2338 pos = hit.method_17777();
        JsonObject result = new JsonObject();
        result.addProperty("方块", blockId(world, pos));
        if (ray.fluid != null) result.addProperty("流体", class_7923.field_41173.method_10221(ray.fluid).toString());
        result.add("xyz", AiScanner.blockCoordinates(pos.method_10263(), pos.method_10264(), pos.method_10260()));
        result.addProperty("命中面", hit.method_17780().method_10151());
        result.addProperty("face", hit.method_17780().method_10146());
        var point = hit.method_17784();
        result.add("命中点", coordinates(point.field_1352, point.field_1351, point.field_1350));
        result.addProperty("距离", AiScanner.round(eye.method_1022(point)));
        return result;
    }

    private static JsonArray coordinates(double x, double y, double z) {
        JsonArray result = new JsonArray();
        result.add(x);
        result.add(y);
        result.add(z);
        return result;
    }

    private static JsonObject status(String state) {
        JsonObject result = new JsonObject();
        result.addProperty("状态", state);
        return result;
    }

    private static String blockId(class_638 world, class_2338 pos) {
        return class_7923.field_41175.method_10221(world.method_8320(pos).method_26204()).toString();
    }

    private static boolean loaded(class_638 world, int x, int z) {
        return world.method_2935().method_12126(x >> 4, z >> 4, false) != null;
    }

    private static int floor(double value) { return (int)Math.floor(value); }

    private static String label(String value) {
        String clean = value.replaceAll("[\\p{Cntrl}§]", " ").strip();
        return clean.substring(0, clean.offsetByCodePoints(0, Math.min(80, clean.codePointCount(0, clean.length()))));
    }
}
