package com.example.sptest.client.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.class_1941;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_265;
import net.minecraft.class_2680;
import net.minecraft.class_2784;
import net.minecraft.class_638;

/** Read-only, local walking routes for storage and exploration. Call on the client thread. */
public final class AiStorageWalk {
    private static final int MAX_EXPANSIONS = 320;
    private static final int HORIZONTAL_RADIUS = 16;
    private static final double VERTICAL_RADIUS = 6.0;
    private static final double EXPLORE_SPACING = 8.0;
    private static final double EXPLORE_ROUTE_LIMIT = 24.0;
    static final int EXPLORE_GOAL_RADIUS = 96;

    static boolean inExploreArea(double x, double z, AiMemory.Position origin) {
        return Math.hypot(x - origin.x() - 0.5, z - origin.z() - 0.5) <= EXPLORE_GOAL_RADIUS;
    }
    private static final double HALF_WIDTH = 0.30;
    private static final double HEIGHT = 1.80;
    private static final double FOOT = 0.18;
    private static final double EPSILON = 1e-5;
    private static final double GROUND_BELOW = 0.055;
    private static final double GROUND_ABOVE = 0.001;
    private static final double JUMP_CLEARANCE = 1.26;
    private static final int[][] DIRECTIONS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private AiStorageWalk() {}

    /**
     * Returns immutable feet waypoints in walking order, with at most one block of rise/drop
     * per edge. The final waypoint may be a loaded, reachable point closer to an unsafe or
     * distant goal. An empty list means no movement is needed or no safe progress was found.
     * Follow the waypoints in order and recheck if the world changes or steering stalls.
     */
    public static List<class_243> findPath(class_638 world, class_243 from, class_243 goal) {
        if (world == null || !valid(from) || !valid(goal)) return List.of();
        return resolve(terrain(world), from, goal);
    }

    /** Checks footing near the given feet position, including AltSession's landing tolerance. */
    public static boolean canStand(class_638 world, class_243 feet) {
        return world != null && valid(feet) && standingY(terrain(world), feet).isPresent();
    }

    /** Returns the nearest safe collision-top height within one block of nearY at this X/Z. */
    public static OptionalDouble standY(class_638 world, double x, double nearY, double z) {
        if (world == null || !valid(x, nearY, z)) return OptionalDouble.empty();
        return nearest(terrain(world).standHeights(x, z, nearY - 1.0, nearY + 1.0), nearY);
    }

    /** One reachable new viewpoint, with the same collision rules as storage walking. */
    static List<class_243> findViewpoint(class_638 world, class_243 from, Set<AiMemory.Position> excluded, AiMemory.Position origin) {
        if (world == null || !valid(from)) return List.of();
        return search(terrain(world), from, null, excluded, origin);
    }

    /** Recheck a planned edge against current terrain before applying movement input. */
    static boolean canWalkEdge(class_638 world, class_243 from, class_243 to) {
        if (world == null || !valid(from) || !valid(to)) return false;
        return canWalkEdge(terrain(world), from, to);
    }

    static boolean canWalkEdge(Terrain terrain, class_243 from, class_243 to) {
        var startY = standingY(terrain, from);
        var endY = standingY(terrain, to);
        if (startY.isEmpty() || endY.isEmpty()) return false;
        double y = startY.getAsDouble(), targetY = endY.getAsDouble();
        return Math.abs(y - targetY) <= 1.0 + EPSILON
                && terrain.transition(new Point(from.field_1352, y, from.field_1350),
                        new Point(to.field_1352, targetY, to.field_1350));
    }

    static List<class_243> resolveViewpoint(Terrain terrain, class_243 from, Set<AiMemory.Position> excluded) {
        return search(terrain, from, null, excluded, null);
    }

    static List<class_243> resolve(Terrain terrain, class_243 from, class_243 goal) {
        return search(terrain, from, goal, Set.of(), null);
    }

    private static List<class_243> search(Terrain terrain, class_243 from, class_243 goal,
                                         Set<AiMemory.Position> excluded, AiMemory.Position origin) {
        OptionalDouble startY = standingY(terrain, from);
        if (startY.isEmpty() || origin != null && !inExploreArea(from.field_1352, from.field_1350, origin)) return List.of();
        Point start = new Point(from.field_1352, startY.getAsDouble(), from.field_1350);
        boolean exploring = goal == null;
        int startX = floor(start.x), startZ = floor(start.z);
        int goalX = exploring ? startX : floor(goal.field_1352);
        int goalZ = exploring ? startZ : floor(goal.field_1350);
        var startBlock = blockPosition(start);

        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::score)
                .thenComparingDouble(Node::remaining).thenComparingInt(Node::order));
        Map<Point, Node> reached = new HashMap<>();
        Map<Column, List<Double>> heights = new HashMap<>();
        Node initial = new Node(start, null, 0.0, exploring ? 0.0 : heuristic(start, goal),
                exploring ? 0.0 : progress(start, goal), 0);
        open.add(initial);
        reached.put(start, initial);
        Node best = initial;
        double bestSpacing = 0.0;
        int order = 1;

        // The queue poll bound also covers stale entries after a shorter route to a node is found.
        for (int i = 0; i < MAX_EXPANSIONS && !open.isEmpty(); i++) {
            Node current = open.remove();
            Point p = current.point;
            if (reached.get(p) != current) continue;
            int x = floor(p.x), z = floor(p.z);

            if (exploring) {
                var point = blockPosition(p);
                if (!point.equals(startBlock) && !point.equals(origin) && !excluded.contains(point)) {
                    double spacing = spacingSquared(point, startBlock);
                    for (var visited : excluded) spacing = Math.min(spacing, spacingSquared(point, visited));
                    // Prefer a viewpoint with fresh coverage. In a confined area, use the most distinct safe stand.
                    if (spacing >= EXPLORE_SPACING * EXPLORE_SPACING) return route(current);
                    if (spacing > bestSpacing) {
                        bestSpacing = spacing;
                        best = current;
                    }
                }
            } else {
                if (current.remaining < best.remaining - EPSILON) best = current;
                if (x == goalX && z == goalZ && Math.abs(p.y - goal.field_1351) <= GROUND_BELOW) {
                    Point end = new Point(goal.field_1352, p.y, goal.field_1350);
                    if (p.equals(end)) return route(current);
                    if (terrain.transition(p, end)) {
                        return route(new Node(end, current, 0.0, 0.0, 0.0, 0));
                    }
                }
            }

            // An off-centre start can leave its cell directly if the larger diagonal sweep is safe.
            Point center = new Point(x + 0.5, p.y, z + 0.5);
            if (!p.equals(center) && (origin == null || inExploreArea(center.x, center.z, origin))) {
                offer(terrain, goal, open, reached, current, center, order++);
            }
            for (int[] direction : DIRECTIONS) {
                int nx = x + direction[0], nz = z + direction[1];
                if (Math.abs(nx - startX) > HORIZONTAL_RADIUS || Math.abs(nz - startZ) > HORIZONTAL_RADIUS
                        || origin != null && !inExploreArea(nx + 0.5, nz + 0.5, origin)) {
                    continue;
                }
                Column column = new Column(nx, floor(p.y), nz);
                for (double y : heights.computeIfAbsent(column, c -> terrain.standHeights(
                        c.x + 0.5, c.z + 0.5, c.y - 1, c.y + 2))) {
                    if (Math.abs(y - p.y) > 1.0 + EPSILON || Math.abs(y - start.y) > VERTICAL_RADIUS) continue;
                    offer(terrain, goal, open, reached, current, new Point(nx + 0.5, y, nz + 0.5), order++);
                }
            }
        }
        return route(best);
    }

    private static void offer(Terrain terrain, class_243 goal, PriorityQueue<Node> open, Map<Point, Node> reached,
                              Node from, Point to, int order) {
        double cost = from.cost + Math.hypot(to.x - from.point.x, to.z - from.point.z)
                + 0.4 * Math.abs(to.y - from.point.y);
        if (goal == null && cost > EXPLORE_ROUTE_LIMIT) return;
        Node old = reached.get(to);
        if (old != null && old.cost <= cost + EPSILON) return;
        if (!terrain.transition(from.point, to)) return;
        Node next = new Node(to, from, cost, goal == null ? cost : cost + heuristic(to, goal),
                goal == null ? 0.0 : progress(to, goal), order);
        reached.put(to, next);
        open.add(next);
    }

    private static List<class_243> route(Node end) {
        List<class_243> result = new ArrayList<>();
        for (Node node = end; node.parent != null; node = node.parent) {
            Point p = node.point;
            result.add(new class_243(p.x, p.y, p.z));
        }
        Collections.reverse(result);
        return List.copyOf(result);
    }

    private static AiMemory.Position blockPosition(Point p) {
        return new AiMemory.Position(floor(p.x), floor(p.y), floor(p.z));
    }

    private static double spacingSquared(AiMemory.Position a, AiMemory.Position b) {
        double dx = (double) a.x() - b.x(), dy = (double) a.y() - b.y(), dz = (double) a.z() - b.z();
        return dx * dx + dy * dy + dz * dz;
    }

    private static double heuristic(Point p, class_243 goal) {
        return Math.abs(p.x - goal.field_1352) + Math.abs(p.z - goal.field_1350)
                + 0.4 * Math.abs(p.y - goal.field_1351);
    }

    private static double progress(Point p, class_243 goal) {
        double dx = p.x - goal.field_1352, dy = p.y - goal.field_1351, dz = p.z - goal.field_1350;
        return dx * dx + dy * dy + dz * dz;
    }

    static OptionalDouble standingY(Terrain terrain, class_243 feet) {
        double y = feet.field_1351;
        return nearest(terrain.standHeights(feet.field_1352, feet.field_1350, y - GROUND_BELOW, y + GROUND_ABOVE), y);
    }

    private static OptionalDouble nearest(List<Double> heights, double y) {
        double best = 0.0, distance = Double.POSITIVE_INFINITY;
        for (double height : heights) {
            double delta = Math.abs(height - y);
            if (delta < distance) {
                best = height;
                distance = delta;
            }
        }
        return distance == Double.POSITIVE_INFINITY ? OptionalDouble.empty() : OptionalDouble.of(best);
    }

    private static Terrain terrain(class_638 world) {
        // ClientWorld.isChunkLoaded(int, int) returns true unconditionally in 1.21.11.
        return new Terrain(world, world.method_2935()::method_12123);
    }

    static final class Terrain {
        private final class_1941 world; // CollisionView
        private final ChunkLoaded loaded;
        private final class_2784 border;
        private final int bottomY;
        private final int topY;
        private final Map<Long, Boolean> chunks = new HashMap<>();

        Terrain(class_1941 world, ChunkLoaded loaded) {
            this.world = world;
            this.loaded = loaded;
            border = world.method_8621();
            bottomY = world.method_31607();
            topY = world.method_31600();
        }

        List<Double> standHeights(double x, double z, double low, double high) {
            low = Math.max(low, bottomY + EPSILON);
            high = Math.min(high, topY + 1.0 - HEIGHT);
            if (low > high) return List.of();
            Point p = new Point(x, low, z);
            class_238 probe = box(p, p, low - EPSILON, high + EPSILON, FOOT);
            if (!loaded(probe)) return List.of();
            List<class_238> surfaces = collisionBoxes(probe);
            List<Double> heights = new ArrayList<>(2);
            for (class_238 surface : surfaces) {
                double y = surface.field_1325;
                if (y < low - EPSILON || y > high + EPSILON || heights.contains(y)
                        || !covers(surface, x, z) || !supported(surfaces, x, y, z)) continue;
                Point feet = new Point(x, y, z);
                if (clear(feet, feet, y, y + HEIGHT)) heights.add(y);
            }
            return heights;
        }

        boolean transition(Point from, Point to) {
            double rise = to.y - from.y;
            if (Math.abs(rise) <= EPSILON) {
                if (!clear(from, to, from.y, from.y + HEIGHT)) return false;
                class_238 probe = box(from, to, from.y - EPSILON, from.y + EPSILON, FOOT);
                List<class_238> surfaces = collisionBoxes(probe);
                // Check the centre and a foot-width core along the whole flat segment.
                int steps = Math.max(1, (int) Math.ceil(Math.hypot(to.x - from.x, to.z - from.z) * 8.0));
                for (int i = 0; i <= steps; i++) {
                    double t = i / (double) steps;
                    if (!supported(surfaces, from.x + (to.x - from.x) * t, from.y,
                            from.z + (to.z - from.z) * t)) return false;
                }
                return true;
            }
            if (rise > 0) {
                // Direct steering jumps up. Reserve headroom through its apex, and clear the takeoff column.
                double top = from.y + JUMP_CLEARANCE + HEIGHT;
                return clear(from, from, from.y, top) && clear(from, to, to.y, top);
            }
            // Walk off the higher support, then land in the lower column.
            return clear(from, to, from.y, from.y + HEIGHT) && clear(to, to, to.y, from.y + HEIGHT);
        }

        private boolean clear(Point from, Point to, double feetY, double headY) {
            class_238 body = box(from, to, feetY + EPSILON, headY - EPSILON, HALF_WIDTH);
            if (!loaded(body)
                    || body.field_1323 < border.method_11976() || body.field_1320 > border.method_11963()
                    || body.field_1321 < border.method_11958() || body.field_1324 > border.method_11977()
                    || world.method_20812(null, body).iterator().hasNext()) return false;

            // Include the surface immediately beneath the entire swept body.
            int minY = floor(feetY - EPSILON), maxY = floor(headY - EPSILON);
            for (int x = floor(body.field_1323); x <= floor(body.field_1320 - EPSILON); x++) {
                for (int z = floor(body.field_1321); z <= floor(body.field_1324 - EPSILON); z++) {
                    for (int y = minY; y <= maxY; y++) {
                        if (hazard(world.method_8320(new class_2338(x, y, z)))) return false;
                    }
                }
            }
            return true;
        }

        private boolean loaded(class_238 box) {
            if (box.field_1322 < bottomY || box.field_1325 > topY + 1.0) return false;
            // Vanilla collision queries inspect a one-block halo for projecting shapes.
            for (int x = (floor(box.field_1323 - EPSILON) - 1) >> 4;
                    x <= (floor(box.field_1320 + EPSILON) + 1) >> 4; x++) {
                for (int z = (floor(box.field_1321 - EPSILON) - 1) >> 4;
                        z <= (floor(box.field_1324 + EPSILON) + 1) >> 4; z++) {
                    long key = ((long) x << 32) | (z & 0xffffffffL);
                    Boolean present = chunks.get(key);
                    if (present == null) {
                        present = loaded.test(x, z);
                        chunks.put(key, present);
                    }
                    if (!present) return false;
                }
            }
            return true;
        }

        private List<class_238> collisionBoxes(class_238 query) {
            List<class_238> result = new ArrayList<>();
            for (class_265 shape : world.method_20812(null, query)) result.addAll(shape.method_1090());
            return result;
        }
    }

    private static boolean supported(List<class_238> surfaces, double x, double y, double z) {
        return supportedAt(surfaces, x, y, z)
                && supportedAt(surfaces, x - FOOT, y, z - FOOT)
                && supportedAt(surfaces, x - FOOT, y, z + FOOT)
                && supportedAt(surfaces, x + FOOT, y, z - FOOT)
                && supportedAt(surfaces, x + FOOT, y, z + FOOT);
    }

    private static boolean supportedAt(List<class_238> surfaces, double x, double y, double z) {
        for (class_238 surface : surfaces) {
            if (Math.abs(surface.field_1325 - y) <= EPSILON && covers(surface, x, z)) return true;
        }
        return false;
    }

    private static boolean covers(class_238 box, double x, double z) {
        return x >= box.field_1323 - EPSILON && x <= box.field_1320 + EPSILON
                && z >= box.field_1321 - EPSILON && z <= box.field_1324 + EPSILON;
    }

    private static class_238 box(Point from, Point to, double low, double high, double halfWidth) {
        return new class_238(Math.min(from.x, to.x) - halfWidth, low, Math.min(from.z, to.z) - halfWidth,
                Math.max(from.x, to.x) + halfWidth, high, Math.max(from.z, to.z) + halfWidth);
    }

    private static boolean hazard(class_2680 state) {
        if (!state.method_26227().method_15769()) return true;
        class_2248 block = state.method_26204();
        return block == class_2246.field_10316 || block == class_2246.field_10027 // Nether/end portals
                || block == class_2246.field_10613 || block == class_2246.field_10422 // Gateway, bubble column
                || block == class_2246.field_10036 || block == class_2246.field_22089 // Fire, soul fire
                || block == class_2246.field_10029 || block == class_2246.field_10092 // Cactus, magma
                || block == class_2246.field_17350 || block == class_2246.field_23860 // Campfires (any state)
                || block == class_2246.field_16999 || block == class_2246.field_10606 // Berries, wither rose
                || block == class_2246.field_27879 || block == class_2246.field_28048 // Powder snow, dripstone
                || block == class_2246.field_10008 || block == class_2246.field_28682 // Moving piston, big dripleaf
                || block == class_2246.field_10343 || block == class_2246.field_16492 // Web, scaffolding
                || block == class_2246.field_10110 || block == class_2246.field_27098; // Frosted ice, lava cauldron
    }

    private static boolean valid(class_243 p) {
        return p != null && valid(p.field_1352, p.field_1351, p.field_1350);
    }

    private static boolean valid(double x, double y, double z) {
        return Math.abs(x) <= 30_000_000 && Math.abs(z) <= 30_000_000 && Math.abs(y) <= 20_000_000;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    @FunctionalInterface
    interface ChunkLoaded { boolean test(int x, int z); }

    private record Point(double x, double y, double z) {}
    private record Column(int x, int y, int z) {}
    private record Node(Point point, Node parent, double cost, double score, double remaining, int order) {}
}
