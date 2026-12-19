package com.example.sptest.client.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_1297;
import net.minecraft.class_155;
import net.minecraft.class_1922;
import net.minecraft.class_1941;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_265;
import net.minecraft.class_2680;
import net.minecraft.class_2784;
import net.minecraft.class_2966;
import net.minecraft.class_3610;

/** Standalone regression fixture using vanilla collision shapes in an in-memory block view. */
public final class AiStorageWalkRegression {
    private static final class_243 START = new class_243(0.5, 1.0, 0.5);

    public static void main(String[] args) {
        class_155.method_36208();
        class_2966.method_12851();
        wallDetour();
        levelChanges();
        unsafeTerrain();
        unloadedAndDistantGoals();
        exploreExclusions();
        exploreViewpoints();
        routePolicy();
        System.out.println("AiStorageWalkRegression passed");
    }

    private static void wallDetour() {
        Grid grid = new Grid();
        for (int z = -2; z <= 2; z++) {
            for (int y = 1; y <= 3; y++) grid.put(2, y, z, class_2246.field_10340);
        }
        var goal = new class_243(5.5, 1.0, 0.5);
        var path = grid.route(START, goal);
        check(last(path).equals(goal), "wall detour reached the goal");
        check(path.stream().anyMatch(p -> Math.abs(p.field_1350 - 0.5) >= 3.0), "detoured beyond the wall");
        check(path.stream().allMatch(grid::canStand), "every waypoint has safe footing");
        check(last(grid.route(new class_243(0.67, 1.035, 0.68), goal)).equals(goal), "off-centre start");
        check(grid.route(START, START).isEmpty(), "already at the goal");
        var occupied = new class_243(2.5, 1.0, 0.5);
        check(!last(grid.route(START, occupied)).equals(occupied), "occupied target yields nearby safe progress");

        for (int x = -1; x <= 1; x++) {
            for (int y = 1; y <= 3; y++) {
                grid.put(x, y, -2, class_2246.field_10340);
                grid.put(x, y, 2, class_2246.field_10340);
            }
        }
        var pocketPath = grid.route(START, goal);
        check(last(pocketPath).equals(goal), "escape a pocket whose opening faces away from the goal");
        check(pocketPath.stream().anyMatch(p -> p.field_1352 < START.field_1352), "detour can move away from the goal");
    }

    private static void levelChanges() {
        Grid grid = new Grid();
        grid.put(1, 1, 0, class_2246.field_10454); // bottom stone slab
        grid.put(2, 1, 0, class_2246.field_10340);
        var slab = new class_243(1.5, 1.5, 0.5);
        var step = new class_243(2.5, 2.0, 0.5);
        check(grid.terrain.standHeights(1.5, 0.5, 1.0, 2.0).equals(List.of(1.5)), "slab collision-top Y");
        check(grid.canStand(new class_243(1.5, 1.549, 0.5)), "accept simulated landing above slab");
        check(!grid.canStand(new class_243(1.5, 1.07, 0.5)), "reject feet inside a slab");
        check(grid.route(START, step).equals(List.of(slab, step)), "two half-block rises");
        check(grid.route(step, START).equals(List.of(slab, START)), "two half-block descents");
        grid.put(1, 1, 0, class_2246.field_10340);
        var fullStep = new class_243(1.5, 2.0, 0.5);
        check(grid.route(START, fullStep).equals(List.of(fullStep)), "one-block jump");
        check(grid.route(fullStep, START).equals(List.of(START)), "one-block controlled drop");
        grid.put(0, 3, 0, class_2246.field_10340);
        check(grid.canStand(START), "starting space is tall enough to stand");
        check(!grid.route(START, fullStep).equals(List.of(fullStep)), "ceiling blocks direct jump");
    }

    private static void unsafeTerrain() {
        Grid grid = new Grid();
        grid.put(1, 1, 0, class_2246.field_10316); // nether portal
        grid.put(2, 1, 0, class_2246.field_10382); // water
        grid.put(3, 1, 0, class_2246.field_10164); // lava
        grid.put(4, 0, 0, class_2246.field_10092); // magma support
        grid.put(5, 0, 0, class_2246.field_10124); // missing floor
        for (int x = 1; x <= 5; x++) {
            check(!grid.canStand(new class_243(x + 0.5, 1.0, 0.5)), "reject unsafe stand at x=" + x);
        }
        var goal = new class_243(6.5, 1.0, 0.5);
        var path = grid.route(START, goal);
        check(last(path).equals(goal) && path.stream().allMatch(grid::canStand), "route avoids unsafe columns");
        grid.put(0, 0, 0, class_2246.field_10124);
        check(grid.route(START, goal).isEmpty(), "unsupported start");
    }

    private static void unloadedAndDistantGoals() {
        Grid grid = new Grid();
        grid.firstUnloadedX = 1; // chunks starting at block X=16
        var farGoal = new class_243(100.5, 1.0, 0.5);
        var path = grid.route(START, farGoal);
        check(last(path).equals(new class_243(14.5, 1.0, 0.5)), "progress stops before unloaded collision halo");
        check(!grid.canStand(new class_243(16.5, 1.0, 0.5)), "unloaded block is never a stand");
        Grid allLoaded = new Grid();
        check(last(allLoaded.route(START, farGoal)).equals(new class_243(16.5, 1.0, 0.5)), "search radius caps progress");
    }

    private static void exploreExclusions() {
        var plain = AiAction.parse(JsonParser.parseString("""
                {"name":"explore","args":{}}
                """).getAsJsonObject());
        var pinned = AiAction.parse(JsonParser.parseString("""
                {"name":"explore","args":{"exclude":[{"x":-3,"y":-24,"z":0},{"x":-3,"y":-24,"z":0}]}}
                """).getAsJsonObject());
        var first = new AiMemory.Position(-3, -24, 0);
        var second = new AiMemory.Position(2, 65, -7);
        check(plain.exploreExclusions().isEmpty(), "explore accepts empty args");
        check(pinned.exploreExclusions().equals(Set.of(first)), "duplicate exclusions are normalized");
        var merged = pinned.withExploreExclusions(List.of(first, second));
        check(merged.exploreExclusions().equals(Set.of(first, second)), "agent history merges with supplied exclusions");
        check(AiAction.parse(merged.toJson()).exploreExclusions().equals(merged.exploreExclusions()), "merged action round-trips");
        check(pinned.exploreExclusions().equals(Set.of(first)), "merge leaves original action intact");
        for (String bad : List.of("null", "{}", "[[-3,-24,0]]", "[{\"x\":1,\"y\":1}]",
                "[{\"x\":0.5,\"y\":1,\"z\":1}]", "[{\"x\":\"1\",\"y\":1,\"z\":1}]",
                "[{\"x\":30000001,\"y\":1,\"z\":1}]")) {
            rejectExploreExclusions(bad);
        }
        var tooMany = new JsonArray();
        var history = new ArrayList<AiMemory.Position>();
        for (int i = 0; i <= AiAction.MAX_EXPLORE_EXCLUSIONS; i++) {
            tooMany.add(JsonParser.parseString("{\"x\":0,\"y\":1,\"z\":" + i + "}"));
            history.add(new AiMemory.Position(0, 1, i));
        }
        rejectExploreExclusions(tooMany.toString());
        var bounded = plain.withExploreExclusions(history).exploreExclusions();
        check(bounded.size() == AiAction.MAX_EXPLORE_EXCLUSIONS && !bounded.contains(history.getFirst())
                && bounded.contains(history.getLast()), "oversized agent history retains recent exclusions");
    }

    private static void rejectExploreExclusions(String value) {
        try {
            AiAction.parse(JsonParser.parseString("{\"name\":\"explore\",\"args\":{\"exclude\":" + value + "}}").getAsJsonObject());
            throw new AssertionError("accepted invalid explore exclude: " + value);
        } catch (IllegalArgumentException expected) {
            // Validation rejected the malformed value.
        }
    }

    private static void exploreViewpoints() {
        Grid grid = new Grid();
        grid.firstUnloadedX = 1;
        grid.put(13, 1, 0, class_2246.field_10382); // water
        grid.put(14, 0, 1, class_2246.field_10092); // magma support
        class_243 start = new class_243(14.5, 1.0, 0.5);
        var visited = new HashSet<AiMemory.Position>();
        var here = start;
        for (int step = 0; step < 6; step++) {
            var path = AiStorageWalk.resolveViewpoint(grid.terrain, here, visited);
            var dest = last(path);
            check(!dest.equals(here), "viewpoint differs from starting stand");
            for (var waypoint : path) {
                check(AiStorageWalk.canWalkEdge(grid.terrain, here, waypoint), "every exploration edge is safe and loaded");
                here = waypoint;
            }
            check(visited.add(new AiMemory.Position((int)Math.floor(dest.field_1352), (int)Math.floor(dest.field_1351),
                    (int)Math.floor(dest.field_1350))), "exploration does not repeat a previous destination");
        }

        Grid room = new Grid();
        for (int x = -1; x <= 2; x++) {
            for (int z = -1; z <= 1; z++) {
                if (z == 0 && (x == 0 || x == 1)) continue;
                for (int y = 1; y <= 3; y++) room.put(x, y, z, class_2246.field_10340);
            }
        }
        var other = new class_243(1.5, 1, 0.5);
        check(AiStorageWalk.resolveViewpoint(room.terrain, START, Set.of()).equals(List.of(other)),
                "use the only safe new stand when preferred spacing is unavailable");
        check(AiStorageWalk.resolveViewpoint(room.terrain, new class_243(0.56, 1.0, 0.56),
                Set.of(new AiMemory.Position(1, 1, 0))).isEmpty(), "do not reuse an excluded stand or count re-centering as progress");
        room.put(1, 1, 0, class_2246.field_10382);
        check(!AiStorageWalk.canWalkEdge(room.terrain, START, other), "route recheck rejects a newly unsafe waypoint");
    }

    private static void routePolicy() {
        check(!AiSkills.preferHome(20.0, 1.0), "walk for a near warehouse");
        check(AiSkills.preferHome(55.0, 6.0), "use home for a far warehouse");
        check(!AiSkills.preferHome(55.0, 43.0), "skip home when its walk is nearly as long");
        check(!AiSkills.needsDeliveryTpa(24.0), "walk to a nearby owner");
        check(AiSkills.needsDeliveryTpa(24.1), "request teleport for a far owner");
        check(AiSkills.needsDeliveryTpa(Double.POSITIVE_INFINITY), "request teleport for an untracked owner");
    }

    private static class_243 last(List<class_243> path) {
        check(!path.isEmpty(), "route is empty");
        return path.getLast();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Grid implements class_1941 {
        private final Map<class_2338, class_2680> blocks = new HashMap<>();
        private final class_2784 border = new class_2784();
        private int firstUnloadedX = Integer.MAX_VALUE;
        private final AiStorageWalk.Terrain terrain = new AiStorageWalk.Terrain(this, (x, z) -> x < firstUnloadedX);

        void put(int x, int y, int z, class_2248 block) {
            blocks.put(new class_2338(x, y, z), block.method_9564());
        }

        List<class_243> route(class_243 start, class_243 goal) {
            return AiStorageWalk.resolve(terrain, start, goal);
        }

        boolean canStand(class_243 feet) {
            return AiStorageWalk.standingY(terrain, feet).isPresent();
        }

        public class_2680 method_8320(class_2338 pos) {
            check(pos.method_10263() >> 4 < firstUnloadedX, "attempt to read an unloaded block");
            return blocks.getOrDefault(pos, (pos.method_10264() == 0 ? class_2246.field_10340 : class_2246.field_10124)
                    .method_9564());
        }

        public class_3610 method_8316(class_2338 pos) { return method_8320(pos).method_26227(); }
        public net.minecraft.class_2586 method_8321(class_2338 pos) { return null; }
        public class_1922 method_22338(int x, int z) {
            check(x < firstUnloadedX, "attempt to query an unloaded collision chunk");
            return this;
        }
        public class_2784 method_8621() { return border; }
        public int method_31607() { return -64; }
        public int method_31605() { return 384; }
        public List<class_265> method_20743(class_1297 except, class_238 box) { return List.of(); }
    }
}
