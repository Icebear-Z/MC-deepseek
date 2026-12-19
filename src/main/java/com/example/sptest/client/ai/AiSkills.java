package com.example.sptest.client.ai;

import com.example.sptest.client.alt.AiContainerSession;
import com.example.sptest.client.alt.AiInput;
import com.example.sptest.client.alt.AiTeleportTransport;
import com.example.sptest.client.alt.AltBaritoneManager;
import com.example.sptest.client.alt.AltSession;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.class_1297;
import net.minecraft.class_1308;
import net.minecraft.class_1309;
import net.minecraft.class_1569;
import net.minecraft.class_1657;
import net.minecraft.class_1747;
import net.minecraft.class_1799;
import net.minecraft.class_1887;
import net.minecraft.class_1890;
import net.minecraft.class_1893;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_3959;
import net.minecraft.class_3965;
import net.minecraft.class_638;
import net.minecraft.class_746;
import net.minecraft.class_7923;
import net.minecraft.class_7924;
import net.minecraft.class_6880;
import net.minecraft.class_9334;

/** One tick-driven local action per alt. All calls run on the client thread. */
public final class AiSkills {
    private static final int CONFIRM_TICKS = 40;
    private static final int GOTO_TICKS = 1_200;
    private static final int MINE_TICKS = 2_400;
    private static final int HUNT_TICKS = 300;
    private static final double BOUNDED_ARRIVAL_HORIZONTAL = 0.18;
    private static final double BOUNDED_ARRIVAL_VERTICAL = 0.055;
    private static final int EXPLORE_TICKS = 480;
    private static final int EXPLORE_STEP_TICKS = 40;

    public record FullContainer(String dimension, AiMemory.Position first, AiMemory.Position other) {}

    public record Outcome(boolean success, String detail, AiMemory.Position reached, FullContainer fullContainer) {
        public Outcome(boolean success, String detail) {
            this(success, detail, null);
        }
        public Outcome(boolean success, String detail, AiMemory.Position reached) {
            this(success, detail, reached, null);
        }
    }

    private enum TravelPhase { HOME, DELIVERY }

    private final AltSession session;
    private Active active;
    private boolean sneaking;

    public AiSkills(AltSession session) {
        this.session = Objects.requireNonNull(session);
    }

    public void start(AiAction action, String owner, UUID ownerUuid) {
        finishActive();
        active = new Active(Objects.requireNonNull(action), owner, ownerUuid);
    }

    public boolean isActive() {
        return active != null;
    }

    public boolean waitingForTravel() {
        return active != null && active.travel != null
                && (active.travel.status() == AiTeleportTransport.Status.PENDING
                || active.travel.status() == AiTeleportTransport.Status.CONFIRMED);
    }

    public void cancel() {
        finishActive();
        if (sneaking) {
            sneaking = false;
            session.setAiSneak(false);
        }
    }

    public Outcome tick() {
        if (active == null) {
            // A persistent stance must not be reapplied after manual takeover.
            if (sneaking && (!session.canUseAiControls() || AltBaritoneManager.isControlling(session))) {
                cancel();
            }
            return null;
        }
        Active skill = active;
        Outcome result;
        if (skill.travel == null && (!session.isReady() || skill.world != session.getWorld() || skill.player != session.getPlayer())) {
            Outcome stopped = skill.interrupted("小号掉线或已切换世界");
            skill.recordStorageResult(stopped);
            cancel();
            return stopped;
        }
        if ((!session.canUseAiControls() && !(waitingForTravel() && session.isAiTeleportLoading()))
                || (AltBaritoneManager.isControlling(session) && !skill.hasBaritone())) {
            Outcome stopped = skill.interrupted("小号正在由手动操作或其他 Baritone 任务控制，AI 已让出控制");
            skill.recordStorageResult(stopped);
            cancel();
            return stopped;
        }
        try {
            skill.ticks++;
            result = skill.tick();
        } catch (RuntimeException e) {
            System.err.println("[Sptest-AI] " + session.getName() + " 技能 " + skill.action.name() + " 异常: " + e);
            result = skill.interrupted("技能发生本地错误");
        }
        if (result != null) {
            skill.recordStorageResult(result);
            finishActive();
        }
        return result;
    }

    private void finishActive() {
        Active skill = active;
        active = null;
        if (skill != null) {
            if (skill.travel != null) session.cancelAiTeleport();
            if (skill.tracksStorage() && !skill.storageRecorded) skill.recordStorageResult(skill.interrupted("任务已停止"));
            skill.stopMotion();
            if (skill.localMining) {
                session.aiStopMining();
            }
            if (skill.action.name().equals("break_block")) {
                session.aiWatchBlock(null);
            }
            if (skill.attackSent) {
                session.aiWatchAttack(-1);
            }
            if (skill.huntTarget != null) {
                session.aiWatchHunt(null);
            }
            if (skill.npcSent) {
                session.aiWatchNpcScreen(false);
            }
            if (skill.dropPending != null) {
                session.aiFinishDrop(skill.dropPending);
            }
            if (skill.container != null) skill.container.close();
            if (skill.eating && skill.player == session.getPlayer() && skill.world == session.getWorld()) {
                session.aiCancelEat();
            }
        }
    }

    private static Outcome ok(String detail) {
        return new Outcome(true, detail);
    }

    private static Outcome fail(String detail) {
        return new Outcome(false, detail);
    }

    static boolean preferHome(double walkingDistance, double distanceFromHome) {
        return walkingDistance > 32.0 && walkingDistance - distanceFromHome >= 16.0;
    }

    static boolean needsDeliveryTpa(double ownerDistance) {
        return ownerDistance > 24.0;
    }

    private static Position center(class_2338 pos) {
        return new Position(pos.method_10263() + 0.5, pos.method_10264() + 0.5, pos.method_10260() + 0.5);
    }

    private static AiMemory.Position memoryPosition(class_2338 pos) {
        return new AiMemory.Position(pos.method_10263(), pos.method_10264(), pos.method_10260());
    }

    private static boolean matchesRememberedContainer(AiContainerSession.Target target, JsonObject snapshot) {
        if (!target.block().equals(snapshot.get("方块").getAsString())) return false;
        var first = snapshot.getAsJsonArray("xyz");
        var second = snapshot.getAsJsonArray("另一半");
        class_2338 a = new class_2338(first.get(0).getAsInt(), first.get(1).getAsInt(), first.get(2).getAsInt());
        if (second == null) return target.other() == null && target.pos().equals(a);
        class_2338 b = new class_2338(second.get(0).getAsInt(), second.get(1).getAsInt(), second.get(2).getAsInt());
        return target.pos().equals(a) && b.equals(target.other()) || target.pos().equals(b) && a.equals(target.other());
    }

    private record Position(double x, double y, double z) {
        static Position of(class_1297 entity) {
            return new Position(entity.method_23317(), entity.method_23318(), entity.method_23321());
        }

        double distance(Position other) {
            return Math.hypot(Math.hypot(x - other.x, z - other.z), y - other.y);
        }

        class_2338 blockPos() {
            return new class_2338((int)Math.floor(x), (int)Math.floor(y), (int)Math.floor(z));
        }

        class_243 vector() {
            return new class_243(x, y, z);
        }
    }

    private final class Active {
        private final AiAction action;
        private class_638 world = session.getWorld();
        private class_746 player = session.getPlayer();
        private int ticks;

        private boolean directInput;
        private boolean moving;
        private int missing;
        private int settled;
        private long teleportSeq;
        private Position progressPos;
        private int progressTick;
        private Position pathTarget;
        private int pathTick;
        private int pathAttempts;
        private int pathRetryTick;
        private List<class_243> explorePath = List.of();
        private class_243 exploreAnchor;
        private int exploreStep, exploreStepSince;
        private boolean exploreJumped;

        private String observedItem;
        private int beforeCount;
        private int beforeFood;
        private int completed;
        private int deadline;
        private boolean eating;
        private boolean localMining;
        private boolean baritoneMining;
        private class_2338 workPos;
        private class_2350 workFace;
        private class_2680 beforeBlock;
        private class_2248 expectedBlock;
        private boolean attackSent;
        private class_1308 huntTarget;
        private boolean huntAttacked;
        private final Position huntStart;
        private List<class_243> boundedPath = List.of();
        private Position boundedGoal;
        private class_243 boundedAnchor;
        private int boundedStep, boundedStepSince;
        private boolean boundedJumped;
        private boolean npcSent;
        private int slot = -1;
        private int swapSlot = -1;
        private int swapDeadline;
        private AltSession.DropRequest dropPending;
        private int dropDeadline;
        private int dropGoal;
        private final String owner;
        private final UUID ownerUuid;
        private AiContainerSession.Menu container;
        private int containerDeadline, deliveryInventoryDeadline;
        private boolean deliveryRouteChosen;
        private int approachDeadline, approachAttempts, approachSince, firstOpenTick, storageArrivalTick;
        private Position approachTarget;
        private final Set<class_2338> triedStands = new HashSet<>();
        private java.util.List<class_243> walkPath = java.util.List.of();
        private Position walkGoal;
        private int walkStep, walkStepSince, walkRetries;
        private long walkSequence;
        private AiTeleportTransport.Operation travel;
        private TravelPhase travelPhase;
        private AiMemory.Identity memoryIdentity;
        private AiMemory.Scope storageScope;
        private AiMemory.Warehouse warehouse;
        private AiTeleportTransport.SetHomeSend warehouseHomeSend;
        private boolean storageRecorded, snapshotPersisted, snapshotDirty = true;
        private JsonObject expectedStorage;
        private AiMemory.Position storagePosition;
        private int transferSource, transferDest, batchLeft;
        private int pendingSlot = -1, pendingAmount, transferCount;
        private class_1799 pendingStack;
        private boolean restoring, delivering;
        private int dropped, deliverySlot;
        private class_1799 deliveryExpected;
        private final int[] received = new int[36];
        private final class_1799[] receivedStacks = new class_1799[36];

        Active(AiAction action, String owner, UUID ownerUuid) {
            this.action = action;
            this.owner = owner;
            this.ownerUuid = ownerUuid;
            this.teleportSeq = session.aiTeleportSequence();
            this.huntStart = action.huntTarget() != null && player != null ? Position.of(player) : null;
        }

        Outcome tick() {
            return switch (action.name()) {
                case "goto" -> goTo();
                case "follow" -> follow();
                case "explore" -> explore();
                case "mine" -> mine();
                case "break_block" -> breakBlock();
                case "place" -> place();
                case "npc" -> npc();
                case "eat" -> eat();
                case "drop", "drophand" -> drop();
                case "container_open", "container_deposit", "container_withdraw", "warehouse_register" -> storage();
                case "container_memory" -> readStorageMemory();
                case "select" -> select();
                case "move" -> move();
                case "plant" -> plant();
                case "look" -> look();
                case "wait" -> ticks >= action.integer("ticks") ? ok("已等待指定时长。") : null;
                case "use" -> use();
                case "sneak" -> stance(true);
                case "stand" -> stance(false);
                case "attack" -> attack();
                case "hunt" -> hunt();
                case "pvp" -> pvp();
                case "guard" -> guard();
                default -> fail("不支持的技能。");
            };
        }

        private Outcome goTo() {
            if (ticks > GOTO_TICKS) {
                return fail("走路超时，未到达目标坐标。");
            }
            Position target = new Position(action.number("x"), action.number("y"), action.number("z"));
            Position here = Position.of(player);
            if (action.exploreOrigin() != null) return boundedGoto(here, target);
            double distance = here.distance(target);
            if (distance <= radius(AiConfig.get().gotoDistance, 1.6)) {
                stopMotion();
                if (teleportSeq != session.aiTeleportSequence()) {
                    teleportSeq = session.aiTeleportSequence();
                    settled = 0;
                }
                if (++settled >= 8 && (player.method_24828() || player.method_31549().field_7479)) {
                    return ok("已到达目标坐标附近，三维距离约 " + Math.round(distance * 10) / 10.0 + " 格。");
                }
                return null;
            }
            settled = 0;
            return navigate(here, target, distance);
        }

        private Outcome boundedGoto(Position here, Position target) {
            if (teleportSeq != session.aiTeleportSequence() || session.isAiTeleportPending()) {
                return fail("小号位置被传送改变或正在传送，步行已停止。");
            }
            if (!insideBoundedArea(here.x, here.z) || !insideBoundedArea(target.x, target.z)) {
                return fail("坐标不在本次任务的维度或活动范围内，步行已停止。");
            }
            if (!AiStorageWalk.canStand(world, target.vector())) {
                return fail("指定坐标未加载或不能安全站立，未前往其他坐标。");
            }
            if (boundedArrived(here, target.vector())) {
                stopDirect();
                return ok("已安全到达指定坐标附近并停下。");
            }
            return walkBounded(here, target, false);
        }

        private boolean insideBoundedArea(double x, double z) {
            var origin = action.exploreOrigin();
            return (origin == null || origin.dimension().equals(session.aiDimension())
                    && AiStorageWalk.inExploreArea(x, z, origin.point()))
                    && (huntStart == null || Math.hypot(x - huntStart.x, z - huntStart.z) <= AiPerception.ENTITY_RADIUS);
        }

        private boolean boundedArrived(Position here, class_243 feet) {
            return player.method_24828() && Math.hypot(feet.field_1352 - here.x, feet.field_1350 - here.z) <= BOUNDED_ARRIVAL_HORIZONTAL
                    && Math.abs(feet.field_1351 - here.y) <= BOUNDED_ARRIVAL_VERTICAL && AiStorageWalk.canStand(world, here.vector());
        }

        private void resetBoundedWalk() {
            stopDirect();
            boundedPath = List.of();
            boundedStep = 0;
        }

        private Outcome walkBounded(Position here, Position target, boolean hunting) {
            if (boundedStep >= boundedPath.size()) {
                if (!player.method_24828()) {
                    stopDirect();
                    return ticks - boundedStepSince >= EXPLORE_STEP_TICKS ? fail("小号未能站稳，已停止步行。") : null;
                }
                boundedGoal = target;
                boundedAnchor = here.vector();
                // The local solver can return partial progress. Do not follow a route that leaves the allowed area.
                boundedPath = AiStorageWalk.findPath(world, boundedAnchor, boundedGoal.vector());
                if (boundedPath.isEmpty() || boundedPath.stream().anyMatch(p -> !insideBoundedArea(p.field_1352, p.field_1350))) {
                    return fail("本次活动范围内没有找到安全的已加载步行路线。");
                }
                boundedStep = 0;
                boundedStepSince = ticks;
                boundedJumped = false;
            }

            var waypoint = boundedPath.get(boundedStep);
            if (!AiStorageWalk.canWalkEdge(world, boundedAnchor, waypoint)) {
                return fail("步行路线已不安全，现已停止。");
            }
            if (boundedArrived(here, waypoint)) {
                stopDirect();
                boundedAnchor = here.vector();
                boundedStepSince = ticks;
                boundedJumped = false;
                if (++boundedStep < boundedPath.size() && hunting && boundedGoal.distance(target) >= 1.5) resetBoundedWalk();
                return null;
            }
            if (ticks - boundedStepSince >= EXPLORE_STEP_TICKS) return fail("步行受阻，现已停止。");

            double dx = waypoint.field_1352 - here.x, dz = waypoint.field_1350 - here.z;
            double dy = waypoint.field_1351 - here.y, horizontal = Math.hypot(dx, dz);
            float yaw = player.method_36454();
            float turn = horizontal < 0.04 ? 0 : yawDelta((float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0) - yaw);
            var input = new AiInput(yaw + clamp(turn, -35, 35), approach(player.method_36455(), 0, 5));
            input.forward = Math.abs(turn) <= 35 && horizontal > 0.13;
            input.jump = input.forward && dy > BOUNDED_ARRIVAL_VERTICAL && player.method_24828() && !boundedJumped;
            if (input.jump) boundedJumped = true;
            var anchor = boundedAnchor;
            directInput = true;
            session.setAiBoundedInput(input, Math.max(0.35, Math.min(1.0, horizontal / 0.215)), teleportSeq,
                    () -> world == session.getWorld() && player == session.getPlayer()
                            && (!hunting || inLocalHuntRange(huntTarget, Position.of(player)))
                            && AiStorageWalk.canWalkEdge(world, anchor, waypoint), this::insideBoundedArea);
            return null;
        }

        private Outcome follow() {
            String name = action.text("target");
            Position target = playerPosition(name);
            if (target == null) {
                stopMotion();
                moving = false;
                progressPos = null;
                return ++missing >= 30 ? fail("目标玩家 " + name + " 已离开小号视野，停止跟随。") : null;
            }
            missing = 0;
            Position here = Position.of(player);
            double stop = radius(AiConfig.get().followDistance, 3.5);
            double start = stop + 0.8;
            double distance = here.distance(target);
            if (moving ? distance <= stop : distance <= start) {
                stopMotion();
                moving = false;
                progressPos = null;
                pathAttempts = 0;
                return null;
            }
            moving = true;
            return navigate(here, target, distance);
        }

        private Outcome explore() {
            if (teleportSeq != session.aiTeleportSequence()) return fail("位置被外部改变，探索已停止。");
            if (ticks > EXPLORE_TICKS) return fail("探索步行超时，未到达新站点。");
            Position here = Position.of(player);
            var origin = action.exploreOrigin();
            if (origin != null && (!origin.dimension().equals(session.aiDimension())
                    || !AiStorageWalk.inExploreArea(here.x, here.z, origin.point()))) {
                return fail("已离开本次探索的维度或活动范围。");
            }
            if (exploreAnchor == null) {
                if (!player.method_24828()) {
                    return ticks >= EXPLORE_STEP_TICKS ? fail("小号尚未站稳，无法安全探索。") : null;
                }
                exploreAnchor = here.vector();
                explorePath = AiStorageWalk.findViewpoint(world, exploreAnchor, action.exploreExclusions(),
                        origin == null ? null : origin.point());
                exploreStepSince = ticks;
                if (explorePath.isEmpty()) return fail("已加载范围内没有找到可安全步行到达的新站点。");
            }

            var waypoint = explorePath.get(exploreStep);
            double dx = waypoint.field_1352 - here.x;
            double dz = waypoint.field_1350 - here.z;
            double dy = waypoint.field_1351 - here.y;
            double horizontal = Math.hypot(dx, dz);
            boolean grounded = player.method_24828();
            // The player can be partly off the starting block before a step or descent is complete.
            if (!AiStorageWalk.canWalkEdge(world, exploreAnchor, waypoint)) {
                return fail("探索路线的落脚点或通道已不安全，现已停止。");
            }
            if (grounded && horizontal <= 0.18 && Math.abs(dy) <= 0.055
                    && AiStorageWalk.canStand(world, here.vector())) {
                stopDirect();
                if (++exploreStep == explorePath.size()) return observedViewpoint(here, waypoint);
                exploreAnchor = here.vector();
                exploreStepSince = ticks;
                exploreJumped = false;
                return null;
            }
            if (ticks - exploreStepSince >= EXPLORE_STEP_TICKS) {
                return fail("探索步行路线受阻，未到达新站点。");
            }

            float yaw = player.method_36454();
            float turn = horizontal < 0.04 ? 0 : yawDelta((float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0) - yaw);
            var input = new AiInput(yaw + clamp(turn, -35, 35), approach(player.method_36455(), 0, 5));
            input.forward = Math.abs(turn) <= 35 && horizontal > 0.13;
            input.jump = input.forward && dy > 0.055 && grounded && !exploreJumped;
            if (input.jump) exploreJumped = true;
            directInput = true;
            session.setAiInput(input, Math.max(0.35, Math.min(1.0, horizontal / 0.215)));
            return null;
        }

        private Outcome observedViewpoint(Position here, class_243 waypoint) {
            // Use the planned collision-top Y; simulated feet may stop slightly above it.
            var reached = memoryPosition(new Position(waypoint.field_1352, waypoint.field_1351, waypoint.field_1350).blockPos());
            var ground = new class_2338(reached.x(), (int)Math.floor(waypoint.field_1351 - 1e-5), reached.z());
            String groundId = class_7923.field_41175.method_10221(world.method_8320(ground).method_26204()).toString();
            var nearby = AiScanner.nearby(world, here.x, here.y, here.z);
            var blocks = nearby.getAsJsonArray("候选");
            List<String> samples = new ArrayList<>();
            for (int i = 0; i < Math.min(3, blocks.size()); i++) {
                samples.add(blocks.get(i).getAsJsonObject().get("方块").getAsString());
            }
            String detail = "已在 " + session.aiDimension() + " 到达新站点 (" + reached.x() + ", " + reached.y() + ", " + reached.z()
                    + ") 并停下。脚下：" + groundId + "。"
                    + (samples.isEmpty() ? "附近未扫描到裸露方块。" : "附近方块：" + String.join("、", samples) + "。");
            return new Outcome(true, detail, reached);
        }

        private Position playerPosition(String name) {
            // Only trust the alt's own dimension and visibility, not the foreground client's coordinates.
            for (class_1657 candidate : world.method_18456()) {
                if (candidate != player && candidate.method_5805() && candidate.method_7334().name().equalsIgnoreCase(name)) {
                    return Position.of(candidate);
                }
            }
            return null;
        }

        private Position verifiedOwnerPosition() {
            if (owner == null || session.getPlayHandler() == null) return null;
            Position match = null;
            for (var candidate : world.method_18456()) {
                if (candidate == player || !candidate.method_5805() || !owner.equalsIgnoreCase(candidate.method_7334().name())) continue;
                UUID uuid = candidate.method_5667();
                var entry = session.getPlayHandler().method_2871(uuid);
                if (entry == null || !owner.equalsIgnoreCase(entry.method_2966().name())
                        || (ownerUuid != null && !ownerUuid.equals(uuid))) continue;
                if (match != null) return null;
                match = Position.of(candidate);
            }
            return match;
        }

        private Outcome navigate(Position here, Position target, double distance) {
            if (hasBaritone()) {
                if (ticks - pathTick >= 240 || (ticks - pathTick >= 30 && pathTarget.distance(target) >= 4.0)) {
                    stopMotion();
                    pathRetryTick = ticks + 6;
                    progressPos = null;
                } else {
                    return null;
                }
            } else if (pathTarget != null) {
                // An idle Baritone process is not evidence of arrival. Give direct steering another bounded attempt.
                pathTarget = null;
                pathRetryTick = ticks + 6;
                progressPos = null;
            }

            double dx = target.x - here.x;
            double dz = target.z - here.z;
            double horizontal = Math.hypot(dx, dz);
            boolean needsVerticalPath = horizontal < 0.35 && Math.abs(target.y - here.y) > 1.1;
            if (progressPos == null || here.distance(progressPos) > 0.45) {
                progressPos = here;
                progressTick = ticks;
            }
            if ((ticks - progressTick >= 24 || needsVerticalPath) && ticks >= pathRetryTick) {
                stopDirect();
                if (pathAttempts >= 3 || !AltBaritoneManager.isAvailable()) {
                    return fail("路线阻塞或有高差，未到达目标；" + (AltBaritoneManager.isAvailable() ? "寻路重试已用完。" : "Baritone 不可用。"));
                }
                pathAttempts++;
                class_2338 goal = target.blockPos();
                if (AltBaritoneManager.startAiGoto(session, this, goal.method_10263(), goal.method_10264(), goal.method_10260())) {
                    pathTarget = target;
                    pathTick = ticks;
                    return null;
                }
                pathRetryTick = ticks + 20;
                progressPos = null;
                return null;
            }
            float yaw = player.method_36454();
            float wantedYaw = horizontal < 0.03 ? yaw : (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            float turn = yawDelta(wantedYaw - yaw);
            float pitch = approach(player.method_36455(), 0.0F, 5.0F);
            AiInput input = new AiInput(yaw + clamp(turn, -9.0F, 9.0F), pitch);
            input.forward = Math.abs(turn) < 45.0F && horizontal >= 0.18;
            double stop = action.name().equals("follow") ? radius(AiConfig.get().followDistance, 3.5)
                    : action.name().equals("goto") ? radius(AiConfig.get().gotoDistance, 1.6) : 2.2;
            double scale = Math.max(0.35, Math.min(1.0, (distance - stop + 0.25) / 1.5));
            input.sprint = distance > stop + 4 && Math.abs(turn) < 15.0F;
            if (input.forward && player.method_24828() && horizontal > 0.4) {
                double frontX = dx / horizontal * 0.45;
                double frontZ = dz / horizontal * 0.45;
                input.jump = !session.aiCanStep(frontX, 0.0, frontZ) && session.aiCanStep(frontX, 1.05, frontZ);
            }
            directInput = true;
            session.setAiInput(input, scale);
            return null;
        }

        private boolean hasBaritone() {
            return AltBaritoneManager.isAiControlling(session, this);
        }

        private void stopDirect() {
            if (directInput) {
                directInput = false;
                session.clearAiInput();
            }
        }

        private void stopMotion() {
            stopDirect();
            AltBaritoneManager.stopAiTask(session, this);
            pathTarget = null;
        }

        private Outcome breakBlock() {
            if (ticks == 1) {
                workPos = new class_2338(action.integer("x"), action.integer("y"), action.integer("z"));
                if (!loaded(workPos)) return fail("目标坐标所在区块还没加载，没有挖其他方块。");
                class_2680 state = world.method_8320(workPos);
                expectedBlock = state.method_26204();
                if (!class_7923.field_41175.method_10221(expectedBlock).toString().equals(canonical(action.text("block")))
                        || state.method_26215() || state.method_26214(world, workPos) < 0) {
                    return fail("目标坐标的方块不匹配或不可破坏，没有挖其他方块。");
                }
            }
            if (!loaded(workPos)) return fail("目标区块已卸载，无法确认破坏结果。");
            if (localMining && session.aiServerBlockState() != null
                    && session.aiServerBlockState().method_26204() != expectedBlock) {
                return ok("服务器确认已打掉指定方块 " + workPos.method_10263() + " "
                        + workPos.method_10264() + " " + workPos.method_10260() + "。");
            }
            class_2680 state = world.method_8320(workPos);
            if (state.method_26204() != expectedBlock) {
                if (!localMining) return fail("瞄准前目标方块已经改变，未破坏其他方块。");
                if (deadline == 0) deadline = ticks + CONFIRM_TICKS;
                return ticks >= deadline ? fail("本地看到方块消失，但未收到服务器确认。") : null;
            }
            if (deadline != 0) return fail("目标方块恢复了，服务器未确认破坏。");
            if (ticks > 400) return fail("破坏指定方块超时，没有换目标。");
            if (!player.method_56093(workPos, 0.0)) return fail("这块不在我的触及范围内，靠近后再叫我；没有挖其他方块。");
            class_3965 hit = exactHit(workPos);
            if (hit == null) return fail("目标方块被挡住，无法直接打到它；没有挖其他方块。");
            if (!localMining) {
                Outcome tool = equipMiningTool(state);
                if (tool != null) return tool;
                if (swapSlot >= 0 || slot != player.method_31548().method_67532()) return null;
                class_243 eye = player.method_33571();
                class_243 point = hit.method_17784();
                double dx = point.field_1352 - eye.field_1352;
                double dy = point.field_1351 - eye.field_1351;
                double dz = point.field_1350 - eye.field_1350;
                float yaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
                float pitch = (float)Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)));
                float currentYaw = player.method_36454(), currentPitch = player.method_36455();
                float delta = yawDelta(yaw - currentYaw);
                session.aiLook(currentYaw + clamp(delta, -12, 12), approach(currentPitch, pitch, 9));
                if (Math.abs(delta) > 12 || Math.abs(pitch - currentPitch) > 9) return null;
                session.aiWatchBlock(workPos);
                workFace = hit.method_17780();
                localMining = true;
                return session.aiContinueMining(workPos, workFace) ? null : fail("无法开始破坏指定方块。");
            }
            session.aiContinueMining(workPos, workFace);
            return null;
        }

        private boolean loaded(class_2338 pos) {
            return world.method_2935().method_12126(pos.method_10263() >> 4, pos.method_10260() >> 4, false) != null;
        }

        private class_3965 exactHit(class_2338 pos) {
            return exactHit(pos, player.method_33571());
        }

        private class_3965 exactHit(class_2338 pos, class_243 eye) {
            double x = pos.method_10263() + 0.5, y = pos.method_10264() + 0.5, z = pos.method_10260() + 0.5;
            class_3965 hit = rayTo(eye, new class_243(x, y, z), pos);
            if (hit != null) return hit;
            for (class_2350 side : class_2350.values()) {
                hit = rayTo(eye, new class_243(x + 0.35 * side.method_10148(), y + 0.35 * side.method_10164(),
                        z + 0.35 * side.method_10165()), pos);
                if (hit != null) return hit;
            }
            return null;
        }

        private class_3965 rayTo(class_243 eye, class_243 point, class_2338 pos) {
            double dx = point.field_1352 - eye.field_1352, dz = point.field_1350 - eye.field_1350;
            if (AiScanner.loadedRayLength(eye.field_1352, eye.field_1350, dx, dz, 1,
                    (cx, cz) -> world.method_2935().method_12126(cx, cz, false) != null) < 1) return null;
            class_3965 hit = world.method_17742(new class_3959(eye, point, class_3959.class_3960.field_17559,
                    class_3959.class_242.field_1348, player));
            return hit.method_17783() == class_239.class_240.field_1332 && pos.equals(hit.method_17777())
                    && eye.method_1025(hit.method_17784()) <= Math.pow(player.method_55754(), 2) ? hit : null;
        }

        private class_1799 miningTool;

        private Outcome equipMiningTool(class_2680 state) {
            if (swapSlot >= 0) {
                if (!class_1799.method_31577(miningTool, stack(swapSlot))) {
                    return ticks >= swapDeadline ? fail("服务器没确认工具移动，未开始挖掘。") : null;
                }
                slot = swapSlot;
                swapSlot = -1;
            } else if (slot < 0) {
                class_6880<class_1887> efficiency = world.method_30349().method_46759(class_7924.field_41265)
                        .flatMap(registry -> registry.method_46746(class_1893.field_9131)).orElse(null);
                int held = player.method_31548().method_67532();
                slot = held;
                double best = toolScore(stack(held), state, efficiency);
                for (int i = 0; i < inventorySlots(); i++) {
                    double score = toolScore(stack(i), state, efficiency);
                    if (score > best) {
                        slot = i;
                        best = score;
                    }
                }
                if (best <= 0) return fail("背包没有能采集这块方块的合适工具，未动手。");
                if (slot >= 9) {
                    miningTool = stack(slot).method_7972();
                    int free = find(class_1799::method_7960, 0, 9);
                    return swap(slot, free < 0 ? held : free);
                }
            }
            if (slot != player.method_31548().method_67532() && !session.aiSelectSlot(slot)) {
                return fail("无法切换到挖掘工具。");
            }
            return null;
        }

        private Outcome mine() {
            String blockName = canonical(action.text("block"));
            class_2960 blockId = class_2960.method_12829(blockName);
            int goal = action.integer("count");
            if (ticks == 1) {
                if (blockId == null || !class_7923.field_41175.method_10250(blockId) || blockName.equals("minecraft:air")) {
                    return fail("未识别到可挖的方块 " + blockName + "。");
                }
                String requested = action.text("item");
                observedItem = requested.isEmpty() ? defaultDrop(blockName) : canonical(requested);
                class_2960 itemId = class_2960.method_12829(observedItem);
                if (itemId == null || !class_7923.field_41178.method_10250(itemId) || observedItem.equals("minecraft:air")) {
                    return fail("无法确定采集产物，请在 mine.item 指定掉落物 ID。");
                }
                beforeCount = inventoryCount(items(observedItem));
                baritoneMining = AltBaritoneManager.startAiMine(session, this, blockName);
            }
            int collected = inventoryCount(items(observedItem)) - beforeCount;
            if (collected >= goal) {
                return ok("背包确认新增 " + collected + " 个 " + observedItem + "（目标 " + goal + "）。");
            }
            String progress = "背包新增 " + Math.max(0, collected) + "/" + goal + " 个 " + observedItem + "。";
            if (ticks >= MINE_TICKS) {
                return fail("采集超时。" + progress);
            }
            if (baritoneMining) {
                if (hasBaritone()) {
                    return null;
                }
                if (deadline == 0) {
                    deadline = ticks + CONFIRM_TICKS;
                }
                return ticks >= deadline ? fail("Baritone 已停止，但采集未达目标。" + progress) : null;
            }
            if (workPos != null) {
                if (world.method_8320(workPos).method_26204() != expectedBlock) {
                    session.aiStopMining();
                    localMining = false;
                    workPos = null;
                    // Air alone is not success; allow the server time to deliver collected items.
                    deadline = ticks + 18;
                    return null;
                }
                if (ticks >= deadline || !player.method_56093(workPos, 0.0)) {
                    return fail("手动挖掘阻塞或超出触及范围。" + progress);
                }
                session.aiContinueMining(workPos, workFace);
                return null;
            }
            if (ticks < deadline) {
                return null;
            }
            expectedBlock = class_7923.field_41175.method_63535(blockId);
            class_3965 hit = reachableBlock(expectedBlock);
            if (hit == null) {
                return fail("未找到手可触及且无遮挡的目标方块；远程采集需要 Baritone。" + progress);
            }
            workPos = hit.method_17777();
            workFace = hit.method_17780();
            deadline = ticks + 400;
            localMining = session.aiContinueMining(workPos, workFace);
            return localMining ? null : fail("无法开始挖掘目标方块。" + progress);
        }

        private class_3965 reachableBlock(class_2248 block) {
            class_2338 origin = Position.of(player).blockPos();
            int bx = origin.method_10263(), by = origin.method_10264(), bz = origin.method_10260();
            class_243 eye = player.method_33571();
            class_3965 best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int dx = -5; dx <= 5; dx++) {
                for (int dy = -5; dy <= 5; dy++) {
                    for (int dz = -5; dz <= 5; dz++) {
                        class_2338 pos = new class_2338(bx + dx, by + dy, bz + dz);
                        if (!player.method_56093(pos, 0.0) || !world.method_22340(pos)) {
                            continue;
                        }
                        class_2680 state = world.method_8320(pos);
                        if (state.method_26204() != block || state.method_26214(world, pos) < 0.0F) {
                            continue;
                        }
                        class_243 center = new class_243(bx + dx + 0.5, by + dy + 0.5, bz + dz + 0.5);
                        double d = eye.method_1025(center);
                        if (d >= bestDistance) {
                            continue;
                        }
                        class_3965 hit = world.method_17742(new class_3959(eye, center,
                                class_3959.class_3960.field_17559, class_3959.class_242.field_1348, player));
                        if (hit.method_17783() == class_239.class_240.field_1332 && pos.equals(hit.method_17777())) {
                            best = hit;
                            bestDistance = d;
                        }
                    }
                }
            }
            return best;
        }

        private Outcome place() {
            if (ticks == 1) {
                class_2338 support = new class_2338(action.integer("x"), action.integer("y"), action.integer("z"));
                class_2350 face = class_2350.method_10143(action.integer("face"));
                if (!(player.method_6047().method_7909() instanceof class_1747 blockItem)) {
                    return fail("手上没有可放置的方块。");
                }
                workPos = support.method_10093(face);
                if (!world.method_22340(support) || !world.method_22340(workPos) || world.method_8320(support).method_26215()) {
                    return fail("点击的支撑方块不在已加载区域或为该位置没有支撑方块。");
                }
                beforeBlock = world.method_8320(workPos);
                if (!beforeBlock.method_45474()) {
                    return fail("要放置的位置已被占用。");
                }
                expectedBlock = blockItem.method_7711();
                if (!session.aiRequestBlockUse(support, face)) {
                    return fail("支撑方块超出交互范围。");
                }
            } else if (world.method_22340(workPos)) {
                class_2680 now = world.method_8320(workPos);
                if (now != beforeBlock && now.method_26204() == expectedBlock) {
                    return ok("世界状态确认目标位置已放置方块。");
                }
            }
            return ticks >= CONFIRM_TICKS ? fail("已尝试放置，但未观察到目标方块。") : null;
        }

        private Outcome npc() {
            if (npcSent) {
                if (session.aiNpcScreenObserved()) {
                    return ok("右键后收到服务器的界面打开请求；后台没有打开本地界面。");
                }
                return ticks >= deadline ? fail("已尝试右键目标，但未收到可验证的交互响应。") : null;
            }
            class_1297 target = world.method_8469(action.integer("id"));
            if (!(target instanceof class_1309) || target == player || !target.method_5805()
                    || !player.method_56094(target, 0.0) || !player.method_6057(target)) {
                return fail("找不到可右键且在触及范围内的目标实体。");
            }
            session.aiWatchNpcScreen(true);
            npcSent = true;
            deadline = ticks + CONFIRM_TICKS;
            return session.aiUseEntity(target.method_5628()) ? null : fail("无法右键目标实体。");
        }

        private Outcome eat() {
            String requested = action.text("item");
            Predicate<class_1799> match = stack -> food(stack) && (requested.isEmpty() || items(requested).test(stack));
            if (eating) {
                if (session.getFood() > beforeFood || inventoryCount(items(observedItem)) < beforeCount) {
                    eating = false;
                    return ok("观察到食物被消耗或饥饿值恢复。");
                }
                return ticks >= deadline ? fail("已尝试进食，但未观察到食物消耗或饥饿值恢复。") : null;
            }
            Outcome preparation = hold(match);
            if (preparation != null || !match.test(player.method_6047())) {
                return preparation;
            }
            observedItem = itemId(player.method_6047());
            beforeCount = inventoryCount(items(observedItem));
            beforeFood = session.getFood();
            deadline = ticks + Math.max(60, player.method_6047().method_7935(player) + CONFIRM_TICKS);
            eating = session.aiRequestEat();
            return eating ? null : fail("无法使用手上的食物。");
        }

        private Outcome readStorageMemory() {
            if (owner == null) return fail("只有主人能查看容器记忆。");
            var identity = new AiMemory.Identity(owner, session.getName());
            var scope = new AiMemory.Scope(session.aiServerKey(), session.aiDimension());
            var entries = AiMemory.get().containers(identity, scope, "", 4);
            if (entries.isEmpty()) return ok("这个维度还没有已保存的容器记录，可在日记查看其他维度的记录。");
            String locations = String.join("、", entries.stream()
                    .map(entry -> entry.snapshot().get("xyz").toString()).toList());
            return ok("这个维度最近确认的容器坐标：" + locations + "。请在日记查看上次确认的内容和时间。");
        }

        private Outcome storage() {
            if (travel != null) return pollStorageTravel();
            if (delivering) return deliverFromStorage();
            boolean registering = action.name().equals("warehouse_register");
            boolean opening = registering || action.name().equals("container_open");
            boolean deposit = action.name().equals("container_deposit");
            if (workPos == null) {
                Outcome preparation = prepareStorage(opening, registering);
                if (preparation != null || travel != null) return preparation;
            }
            if (container == null) return approachStorage();
            if (!Objects.equals(storageScope.dimension(), session.aiDimension())) {
                return storageFailure("小号不在目标容器的维度");
            }
            if (!container.usable()) return storageFailure("容器已关闭、改变或离开触及范围");
            if (!container.ready()) {
                return ticks >= containerDeadline ? storageFailure("没有收到指定容器的完整菜单确认") : null;
            }
            if (opening) {
                var snapshot = rememberStorage();
                if (registering) return setWarehouseHome();
                var contents = snapshot.getAsJsonArray("内容");
                String actionText = snapshotPersisted ? "已打开并记下容器 " : "已查看容器 ";
                String diaryNote = memoryIdentity != null && !snapshotPersisted ? "日记写入失败。" : "";
                if (contents.isEmpty()) return ok(actionText + snapshot.get("xyz") + "：空的。" + diaryNote);
                var detail = new StringBuilder(actionText).append(snapshot.get("xyz")).append("：");
                for (int i = 0; i < Math.min(contents.size(), 5); i++) {
                    var item = contents.get(i).getAsJsonObject();
                    if (i > 0) detail.append("、");
                    String name = item.get("名称").getAsString();
                    detail.append(name.codePointCount(0, name.length()) > 20
                            ? name.substring(0, name.offsetByCodePoints(0, 20)) + "…" : name);
                    detail.append('×').append(item.get("数量").getAsInt());
                }
                if (contents.size() > 5) detail.append(" 等共 ").append(contents.size()).append(" 种");
                return ok(detail.append('。').append(diaryNote).toString());
            }
            if (pendingSlot >= 0) {
                var result = container.result();
                if (result != AiContainerSession.Result.CONFIRMED) {
                    if (result == AiContainerSession.Result.UNKNOWN || ticks >= containerDeadline) {
                        return storageFailure("服务器没有确认预期的槽位和光标变化");
                    }
                    return null;
                }
                snapshotDirty = true;
                if (pendingAmount > 0) {
                    transferCount += pendingAmount;
                    batchLeft -= pendingAmount;
                    if (!deposit && action.flag("give")) {
                        int index = container.inventorySlot(pendingSlot);
                        received[index] += pendingAmount;
                        receivedStacks[index] = container.stack(pendingSlot).method_7972();
                    }
                }
                container.consumeClick();
                pendingSlot = -1;
            }
            int requested = action.integer("count");
            if (container.cursor().method_7960()) {
                batchLeft = 0;
                restoring = false;
                if (snapshotDirty) rememberStorage();
                if (transferCount == requested) {
                    container.close();
                    container = null;
                    if (!action.flag("give")) return ok("服务器确认已" + (deposit ? "存入 " : "取出到背包 ")
                            + transferCount + " 个 " + storageItemName() + "。"
                            + (snapshotPersisted ? "已更新容器日记。" : memoryIdentity != null ? "日记写入失败。" : ""));
                    delivering = true;
                    containerDeadline = ticks + GOTO_TICKS;
                    return null;
                }
                return startStorageBatch(deposit, requested - transferCount);
            }
            if (restoring) return storageFailure("光标没有清空");
            var cursor = container.cursor();
            if (pendingStack == null || !class_1799.method_31577(cursor, pendingStack)) return storageFailure("光标物品已改变");
            if (batchLeft == 0) {
                var source = container.stack(transferSource);
                if (container.capacity(transferSource, cursor) < cursor.method_7947()) {
                    return storageFailure("原槽已改变，无法确认余量可退回");
                }
                restoring = true;
                return clickStorage(transferSource, false, cursor.method_46651(source.method_7947() + cursor.method_7947()),
                        class_1799.field_8037, 0);
            }
            var dest = container.stack(transferDest);
            int fullMove = Math.min(container.capacity(transferDest, cursor), cursor.method_7947());
            if (fullMove < batchLeft) return storageFailure("目标槽在操作中改变");
            boolean right = fullMove > batchLeft;
            int amount = right ? 1 : fullMove;
            return clickStorage(transferDest, right, cursor.method_46651(dest.method_7947() + amount),
                    cursor.method_46651(cursor.method_7947() - amount), amount);
        }

        private Outcome prepareStorage(boolean opening, boolean registering) {
            if (session.aiServerKey() == null || session.aiDimension() == null) return fail("无法识别当前服务器或维度。");
            storageScope = new AiMemory.Scope(session.aiServerKey(), session.aiDimension());
            if (owner != null) memoryIdentity = new AiMemory.Identity(owner, session.getName());
            if ((registering || action.flag("give")) && memoryIdentity == null) return fail("只有主人能登记仓库或要求取物交付。");
            if (!opening) {
                observedItem = canonical(action.text("item"));
                var id = class_2960.method_12829(observedItem);
                if (id == null || !class_7923.field_41178.method_10250(id) || observedItem.equals("minecraft:air")) {
                    return fail("未识别到指定物品 ID，没有移动物品。");
                }
            }
            approachDeadline = ticks + GOTO_TICKS;
            String alias = action.text("warehouse");
            if (alias.isEmpty()) {
                workPos = new class_2338(action.integer("x"), action.integer("y"), action.integer("z"));
                if (registering && AiMemory.get().hasWarehouseAlias(memoryIdentity, storageScope, action.text("alias"))) {
                    return fail("已有这个仓库名，没有覆盖家点。");
                }
                return null;
            }
            if (memoryIdentity == null) return fail("只有主人能使用日记中的仓库。");
            warehouse = AiMemory.get().warehouse(memoryIdentity, storageScope, alias).orElse(null);
            if (warehouse == null) return fail("没找到唯一的仓库「" + alias + "」，没有传送或改找其他箱子。");
            storageScope = warehouse.scope();
            storagePosition = warehouse.containerPosition();
            workPos = new class_2338(storagePosition.x(), storagePosition.y(), storagePosition.z());
            expectedStorage = AiMemory.get().container(memoryIdentity, storageScope, storagePosition)
                    .map(AiMemory.Container::snapshot).orElse(null);
            if (expectedStorage == null) return fail("仓库没有已确认的箱子记录，没有传送。");
            boolean crossDimension = !storageScope.dimension().equals(session.aiDimension());
            var home = warehouse.homeName() == null || warehouse.homeName().isBlank() ? null
                    : AiMemory.get().home(memoryIdentity, storageScope, warehouse.homeName()).orElse(null);
            if (home != null) {
                var hp = home.position();
                Position landing = new Position(hp.x() + 0.5, hp.y(), hp.z() + 0.5);
                Position chest = center(workPos);
                if (crossDimension || preferHome(Position.of(player).distance(chest), landing.distance(chest))) {
                    stopMotion();
                    travel = session.startAiHome(home.name(), home.scope().dimension(), landing.x, landing.y, landing.z);
                    if (travel == null) return storageFailure("当前无法请求回仓库家点");
                    travelPhase = TravelPhase.HOME;
                    return null;
                }
            }
            return crossDimension ? storageFailure("仓库在另一维度，且没有记录可用来尝试返回的家点") : null;
        }

        private Outcome approachStorage() {
            if (!storageScope.dimension().equals(session.aiDimension())) return storageFailure("小号不在目标容器的维度");
            if (ticks >= approachDeadline) return storageFailure("走到指定容器超时");
            boolean loaded = loaded(workPos);
            var target = loaded ? AiContainerSession.Target.at(world, workPos) : null;
            if (loaded && target == null) {
                var state = world.method_8320(workPos);
                if (state.method_26204() instanceof net.minecraft.class_2281
                        && state.method_11654(net.minecraft.class_2281.field_10770) != net.minecraft.class_2745.field_12569
                        && !loaded(net.minecraft.class_2281.method_72581(workPos, state))) {
                    // The other half can briefly be missing while crossing a chunk boundary.
                } else return storageFailure("指定坐标已不是可识别的箱子或木桶");
            }
            if (target == null && ticks - storageArrivalTick < 40) return null;
            if (target != null && expectedStorage != null && !matchesRememberedContainer(target, expectedStorage)) {
                return storageFailure("指定位置的容器类型或双箱结构已改变");
            }
            if (sneaking) {
                sneaking = false;
                session.setAiSneak(false);
            }
            Position here = Position.of(player);
            boolean stableStand = player.method_24828() && AiStorageWalk.canStand(world, here.vector());
            boolean registering = action.name().equals("warehouse_register");
            var hit = target != null && (!registering || stableStand) && player.method_56093(workPos, 0.0)
                    ? exactHit(workPos) : null;
            if (hit != null) {
                stopMotion();
                if (firstOpenTick == 0) firstOpenTick = ticks;
                // Let the last movement settle before opening the container.
                if (ticks - firstOpenTick < 3) return null;
                aimAt(hit.method_17784());
                container = session.aiContainers().begin(target, hit);
                if (container == null) return ticks - firstOpenTick >= CONFIRM_TICKS
                        ? storageFailure("打不开指定容器；请检查现有菜单、自动点击和光标") : null;
                containerDeadline = ticks + CONFIRM_TICKS;
                return null;
            }
            firstOpenTick = 0;
            if (target == null) {
                // Move into chunk range without aiming to occupy the container's block.
                Position toward = center(workPos);
                if (here.distance(toward) < 5.0) {
                    stopMotion();
                    return null;
                }
                return walkTowardStorage(here, toward);
            }
            if (approachTarget != null && (here.distance(approachTarget) < 0.35 || ticks - approachSince >= 230)) {
                abandonStand();
            }
            if (approachTarget == null) {
                if (approachAttempts >= 4) return storageFailure("没有走到能打开指定容器的位置");
                approachTarget = chooseStorageStand(here);
                if (approachTarget == null) return storageFailure("指定容器周围没有找到可站立且能打开它的位置");
                approachAttempts++;
                approachSince = ticks;
            }
            Outcome walked = walkTowardStorage(here, approachTarget);
            if (walked != null) abandonStand();
            return null;
        }

        private void abandonStand() {
            if (approachTarget != null) triedStands.add(approachTarget.blockPos());
            approachTarget = null;
            resetNavigation();
        }

        private void resetNavigation() {
            stopMotion();
            walkGoal = null;
            walkPath = java.util.List.of();
            walkRetries = 0;
        }

        private Outcome walkTowardStorage(Position here, Position target) {
            long sequence = session.aiTeleportSequence();
            if (walkGoal == null || walkGoal.distance(target) >= 1.5 || walkSequence != sequence) {
                resetNavigation();
                walkGoal = target;
                walkSequence = sequence;
            }
            if (walkStep < walkPath.size() && ticks - walkStepSince >= 40) {
                stopDirect();
                walkPath = java.util.List.of();
                if (++walkRetries >= 3) return fail("附近的步行路线被挡住了");
            }
            if (walkStep >= walkPath.size()) {
                walkPath = AiStorageWalk.findPath(world, here.vector(), target.vector());
                walkStep = 0;
                walkStepSince = ticks;
                if (walkPath.isEmpty()) {
                    stopDirect();
                    return fail("没有找到安全的步行路线");
                }
            }
            var waypoint = walkPath.get(walkStep);
            if (!AiStorageWalk.canStand(world, waypoint)) {
                resetNavigation();
                return null;
            }
            double dx = waypoint.field_1352 - here.x;
            double dz = waypoint.field_1350 - here.z;
            double dy = waypoint.field_1351 - here.y;
            double horizontal = Math.hypot(dx, dz);
            if (horizontal <= 0.18 && Math.abs(dy) <= 0.14 && player.method_24828()) {
                walkStep++;
                walkStepSince = ticks;
                walkRetries = 0;
                stopDirect();
                return null;
            }
            float yaw = player.method_36454();
            float turn = horizontal < 0.04 ? 0 : yawDelta((float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0) - yaw);
            var input = new AiInput(yaw + clamp(turn, -35, 35), approach(player.method_36455(), 0, 5));
            input.forward = Math.abs(turn) <= 35 && horizontal > 0.13;
            input.jump = input.forward && dy > 0.01 && horizontal <= 1.10 && player.method_24828();
            directInput = true;
            session.setAiInput(input, Math.max(0.35, Math.min(1.0, horizontal / 0.215)));
            return null;
        }

        private Position chooseStorageStand(Position here) {
            Position best = null;
            double bestCost = Double.POSITIVE_INFINITY;
            double eyeHeight = player.method_33571().field_1351 - player.method_23318();
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        var pos = new class_2338(workPos.method_10263() + dx, workPos.method_10264() + dy, workPos.method_10260() + dz);
                        if (!loaded(pos)) continue;
                        double x = pos.method_10263() + 0.5, z = pos.method_10260() + 0.5;
                        double y = AiStorageWalk.standY(world, x, pos.method_10264(), z).orElse(Double.NaN);
                        if (!Double.isFinite(y)) continue;
                        var candidate = new Position(x, y, z);
                        if (triedStands.contains(candidate.blockPos())) continue;
                        double cost = here.distance(candidate) + Math.abs(y - workPos.method_10264()) * 0.35;
                        if (cost >= bestCost || exactHit(workPos, new class_243(candidate.x, candidate.y + eyeHeight, candidate.z)) == null) continue;
                        best = candidate;
                        bestCost = cost;
                    }
                }
            }
            return best;
        }

        private JsonObject rememberStorage() {
            var snapshot = container.remember();
            storagePosition = memoryPosition(workPos);
            snapshotDirty = false;
            if (memoryIdentity != null) {
                snapshotPersisted = AiMemory.get().rememberContainer(memoryIdentity, storageScope, storagePosition, snapshot);
            }
            return snapshot;
        }

        private Outcome setWarehouseHome() {
            if (!snapshotPersisted) return fail("已看过箱子，但日记写入失败，未发送 /sethome。");
            String alias = action.text("alias");
            String homeName = "jj_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            AiMemory memory = AiMemory.get();
            if (!memory.canRegisterWarehouse(memoryIdentity, storageScope, alias, homeName)) {
                return fail("已记下箱子，但仓库名或家点名不可用，或日记容量已满，未发送 /sethome。");
            }
            container.close();
            container = null;
            var at = Position.of(player);
            if (!player.method_24828() || !AiStorageWalk.canStand(world, at.vector())) {
                return fail("已记下箱子，但脚下不是稳定站位，未发送 /sethome。");
            }
            // Normalize the small feet offset from the background movement simulator before sending.
            double feetY = AiStorageWalk.standY(world, at.x, at.y, at.z).orElse(at.y);
            var intendedStand = memoryPosition(new Position(at.x, feetY + 1.0e-5, at.z).blockPos());
            warehouseHomeSend = session.sendAiSetHome(homeName);
            if (warehouseHomeSend == AiTeleportTransport.SetHomeSend.BLOCKED) {
                return fail("已记下箱子，但当前条件不允许发送 /sethome。");
            }
            if (warehouseHomeSend == AiTeleportTransport.SetHomeSend.SEND_FAILED) {
                return fail("发送 /sethome 时本地发生错误，发送结果未知，未登记仓库。");
            }
            if (!memory.registerWarehouseAfterSetHomeSend(memoryIdentity, storageScope, alias, storagePosition, homeName, intendedStand)) {
                return fail("/sethome " + homeName + " 已发送，但日记保存失败，未登记仓库。");
            }
            return ok("已登记仓库「" + alias + "」并记录拟设家点；已发送 /sethome，待实际返回验证。");
        }

        private Outcome pollStorageTravel() {
            if (travel.status() == AiTeleportTransport.Status.PENDING) return null;
            if (travel.status() != AiTeleportTransport.Status.CONFIRMED) {
                return storageFailure(travel.detail().isBlank() ? "传送未获确认" : travel.detail());
            }
            if (!session.isAiTeleportCurrent(travel)) return storageFailure("确认后小号的位置或控制权已变化");
            TravelPhase finished = travelPhase;
            travel = null;
            travelPhase = null;
            player = session.getPlayer();
            world = session.getWorld();
            teleportSeq = session.aiTeleportSequence();
            resetNavigation();
            if (finished == TravelPhase.HOME) {
                AiMemory.get().markHomeReturnVerified(memoryIdentity, storageScope, warehouse.homeName());
                storageArrivalTick = ticks;
                approachDeadline = ticks + GOTO_TICKS;
            }
            if (finished == TravelPhase.DELIVERY) {
                deliveryInventoryDeadline = ticks + CONFIRM_TICKS;
                containerDeadline = ticks + GOTO_TICKS;
                missing = 0;
            }
            return null;
        }

        private boolean deliveryStacksMatch() {
            for (int i = 0; i < received.length; i++) {
                if (received[i] > 0 && !class_1799.method_7973(stack(i), receivedStacks[i])) return false;
            }
            return true;
        }

        private Outcome startStorageBatch(boolean deposit, int remaining) {
            int split = container.storageSlots(), end = container.size();
            boolean found = false;
            for (int source = deposit ? split : 0; source < (deposit ? end : split); source++) {
                class_1799 stack = container.stack(source);
                if (!storageMatches(stack)) continue;
                found = true;
                for (int dest = deposit ? 0 : split; dest < (deposit ? split : end); dest++) {
                    int capacity = container.capacity(dest, stack);
                    if (!deposit && action.flag("give")) {
                        int inventory = container.inventorySlot(dest);
                        if (received[inventory] > 0 && !class_1799.method_7973(container.stack(dest), receivedStacks[inventory])) continue;
                    }
                    if (capacity <= 0) continue;
                    transferSource = source;
                    transferDest = dest;
                    batchLeft = Math.min(remaining, Math.min(capacity, stack.method_7947()));
                    // A half pickup reduces single-item placement clicks for requests of half a stack or less.
                    int half = (stack.method_7947() + 1) / 2;
                    boolean right = batchLeft <= half && half < stack.method_7947();
                    int pickup = right ? half : stack.method_7947();
                    pendingStack = stack.method_7972();
                    return clickStorage(source, right, stack.method_46651(stack.method_7947() - pickup),
                            stack.method_46651(pickup), 0);
                }
            }
            Outcome failure = storageFailure(found ? (deposit ? "容器没有可用槽位" : "背包没有可用槽位")
                    : (deposit ? "背包没有更多匹配物品" : "容器没有更多匹配物品"));
            if (!found || !deposit || transferCount != 0 || pendingSlot >= 0 || container.cursorMayHoldItems()) return failure;
            var target = container.target();
            return new Outcome(false, failure.detail(), null, new FullContainer(storageScope.dimension(),
                    memoryPosition(target.pos()), target.other() == null ? null : memoryPosition(target.other())));
        }

        private Outcome clickStorage(int slot, boolean right, class_1799 afterSlot, class_1799 afterCursor, int amount) {
            pendingSlot = slot;
            pendingAmount = amount;
            if (!container.click(slot, right, afterSlot, afterCursor)) {
                pendingSlot = -1;
                return storageFailure("无法发送下一次确定的容器操作");
            }
            containerDeadline = ticks + CONFIRM_TICKS;
            return null;
        }

        private boolean storageMatches(class_1799 stack) {
            String name = action.text("display");
            return !stack.method_7960() && observedItem.equals(itemId(stack))
                    && (name.isEmpty() || name.equals(AiContainerSession.displayName(stack)));
        }

        private String storageItemName() {
            String name = action.text("display");
            return name.isEmpty() ? observedItem : name;
        }

        private boolean tracksStorage() {
            return switch (action.name()) {
                case "container_open", "container_deposit", "container_withdraw", "warehouse_register" -> true;
                default -> false;
            };
        }

        private boolean transfersItems() {
            return action.name().equals("container_deposit") || action.name().equals("container_withdraw");
        }

        private boolean confirmedClick() {
            return pendingSlot >= 0 && container != null && container.result() == AiContainerSession.Result.CONFIRMED;
        }

        private int confirmedDropped() {
            return dropped + (dropPending != null && dropPending.result() == AltSession.DropResult.CONFIRMED ? dropPending.count() : 0);
        }

        private void recordStorageResult(Outcome result) {
            if (!tracksStorage() || storageRecorded || memoryIdentity == null || storageScope == null) return;
            storageRecorded = true;
            try {
                int requested = transfersItems() ? action.integer("count") : -1;
                int actual = transfersItems() ? transferCount + (confirmedClick() ? pendingAmount : 0) : -1;
                boolean uncertain = pendingSlot >= 0 && !confirmedClick() || (container != null && container.cursorMayHoldItems());
                if (action.name().equals("container_open") && container != null && storagePosition == null) {
                    uncertain = true;
                }
                uncertain |= warehouseHomeSend == AiTeleportTransport.SetHomeSend.SEND_FAILED;
                var status = result.success() && action.name().equals("warehouse_register") ? AiMemory.Outcome.REGISTERED
                        : result.success() || delivering ? AiMemory.Outcome.CONFIRMED
                        : uncertain ? AiMemory.Outcome.UNKNOWN : actual > 0 || snapshotPersisted ? AiMemory.Outcome.PARTIAL : AiMemory.Outcome.FAILED;
                var pos = storagePosition != null ? storagePosition : workPos == null ? null : memoryPosition(workPos);
                AiMemory.get().recordEvent(memoryIdentity, storageScope, action.name(), status, pos, observedItem,
                        requested, actual, delivering ? "服务器确认已从容器取出指定数量到背包。" : result.detail());
                if (delivering) {
                    int confirmed = confirmedDropped();
                    String dimension = session.aiDimension();
                    var scope = dimension == null ? storageScope : new AiMemory.Scope(storageScope.server(), dimension);
                    var dropStatus = result.success() ? AiMemory.Outcome.CONFIRMED
                            : dropPending != null && confirmed == dropped ? AiMemory.Outcome.UNKNOWN
                            : confirmed > 0 ? AiMemory.Outcome.PARTIAL : AiMemory.Outcome.FAILED;
                    AiMemory.get().recordEvent(memoryIdentity, scope, "container_delivery", dropStatus, null,
                            observedItem, requested, confirmed, result.detail());
                }
            } catch (RuntimeException error) {
                System.err.println("[Sptest-AI] 无法记录存取结果: " + error.getClass().getSimpleName());
            }
        }

        private Outcome interrupted(String reason) {
            if (tracksStorage()) return storageFailure(reason);
            return dropPending == null ? fail(reason + "，未确认完成。") : dropUnknown(reason);
        }

        private Outcome storageFailure(String reason) {
            if (!transfersItems()) return fail(reason + "。");
            if (delivering) {
                int confirmed = confirmedDropped();
                return fail(reason + "；已确认从容器取出 " + transferCount + " 个，已确认丢出 " + confirmed + " 个。"
                        + (dropPending != null && confirmed == dropped ? "最后一次丢出结果未知，未自动重试。"
                        : confirmed == 0 ? "没有发送待确认的丢出请求，请在小号背包查看。" : "未确认主人拾取。"));
            }
            int confirmed = transferCount + (confirmedClick() ? pendingAmount : 0);
            return fail(reason + "；已确认" + (action.name().equals("container_deposit") ? "存入 " : "取出到背包 ")
                    + confirmed + "/" + action.integer("count") + " 个。"
                    + (pendingSlot >= 0 && !confirmedClick() ? "最后一次操作结果未知，未自动重试。" : "")
                    + (container != null && container.cursorMayHoldItems() ? "未确认光标上的物品已退回原槽。" : ""));
        }

        private Outcome deliverFromStorage() {
            if (dropPending != null) {
                if (dropPending.result() == AltSession.DropResult.CONFIRMED) {
                    int amount = dropPending.count();
                    dropped += amount;
                    received[deliverySlot] -= amount;
                    receivedStacks[deliverySlot] = deliveryExpected;
                    session.aiFinishDrop(dropPending);
                    dropPending = null;
                    if (dropped == transferCount) return ok("已确认从容器取出 " + transferCount + " 个 " + storageItemName()
                            + "，并在 " + owner + " 身旁丢出；未确认对方拾取。");
                } else if (dropPending.result() == AltSession.DropResult.UNKNOWN || ticks >= dropDeadline) {
                    return storageFailure("丢出时没有得到预期回包");
                } else return null;
            }
            if (ticks >= containerDeadline) return storageFailure("接近主人超时或交付未完成");
            if (!deliveryStacksMatch()) {
                stopMotion();
                if (deliveryInventoryDeadline > ticks) return null;
                return storageFailure("无法核对取出的物品所在背包槽，未进一步丢出");
            }
            deliveryInventoryDeadline = 0;
            Position target = verifiedOwnerPosition();
            Position here = Position.of(player);
            double distance = target == null ? Double.POSITIVE_INFINITY : here.distance(target);
            if (!deliveryRouteChosen) {
                deliveryRouteChosen = true;
                if (needsDeliveryTpa(distance)) {
                    stopMotion();
                    travel = session.startAiTpa(owner, ownerUuid);
                    if (travel == null) return storageFailure("现在无法向主人发送传送请求");
                    travelPhase = TravelPhase.DELIVERY;
                    return null;
                }
            }
            if (target == null) {
                stopMotion();
                return ++missing >= 30 ? storageFailure("小号已看不到主人") : null;
            }
            missing = 0;
            if (distance > 2.4) {
                Outcome result = walkTowardStorage(here, target);
                return result == null ? null : storageFailure(result.detail());
            }
            stopMotion();
            if (!clearDeliveryPath(target)) return storageFailure("主人近旁有方块遮挡，没有朝障碍物丢出");
            for (int i = 0; i < received.length; i++) {
                if (received[i] <= 0 || !class_1799.method_7973(stack(i), receivedStacks[i])) continue;
                class_1799 source = stack(i);
                boolean whole = received[i] == source.method_7947();
                deliverySlot = i;
                deliveryExpected = source.method_46651(source.method_7947() - (whole ? received[i] : 1));
                aimAt(new class_243(target.x, target.y + 1, target.z));
                dropPending = session.aiRequestDrop(i, whole);
                dropDeadline = ticks + CONFIRM_TICKS;
                return dropPending == null ? storageFailure("当前不能发送丢出请求") : null;
            }
            return storageFailure("已取出物品的背包槽发生变化，没有丢出其他物品");
        }

        private boolean clearDeliveryPath(Position target) {
            class_243 eye = player.method_33571();
            class_243 feet = new class_243(target.x, target.y + 1, target.z);
            double dx = feet.field_1352 - eye.field_1352, dz = feet.field_1350 - eye.field_1350;
            return AiScanner.loadedRayLength(eye.field_1352, eye.field_1350, dx, dz, 1,
                    (cx, cz) -> world.method_2935().method_12126(cx, cz, false) != null) >= 1
                    && world.method_17742(new class_3959(eye, feet, class_3959.class_3960.field_17559,
                    class_3959.class_242.field_1348, player)).method_17783() == class_239.class_240.field_1333;
        }

        private void aimAt(class_243 point) {
            class_243 eye = player.method_33571();
            double dx = point.field_1352 - eye.field_1352, dz = point.field_1350 - eye.field_1350;
            float yaw = Math.hypot(dx, dz) < 1e-6 ? player.method_36454() : (float)Math.toDegrees(Math.atan2(-dx, dz));
            session.aiLook(yaw, (float)-Math.toDegrees(Math.atan2(point.field_1351 - eye.field_1351, Math.hypot(dx, dz))));
        }

        private Outcome drop() {
            boolean heldOnly = action.name().equals("drophand");
            int requested = action.integer("count");
            if (dropPending != null) {
                AltSession.DropResult result = dropPending.result();
                if (result == AltSession.DropResult.CONFIRMED) {
                    completed += dropPending.count();
                    session.aiFinishDrop(dropPending);
                    dropPending = null;
                    if (completed == dropGoal) {
                        return ok("小号背包已确认丢出 " + completed + " 个物品。");
                    }
                } else if (result == AltSession.DropResult.UNKNOWN || ticks >= dropDeadline) {
                    return dropUnknown(result == AltSession.DropResult.UNKNOWN ? "没有得到预期的槽位结果" : "等待服务器槽位更新超时");
                } else {
                    return null;
                }
            }
            int source = player.method_31548().method_67532();
            if (!heldOnly) {
                Predicate<class_1799> match = items(action.text("item"));
                if (!match.test(stack(source))) {
                    source = find(match, 0, inventorySlots());
                    if (source < 0) {
                        return fail("小号背包中没有更多目标物品，已确认 " + completed + "/" + requested + " 个。");
                    }
                }
            } else if (stack(source).method_7960()) {
                return fail("当前手上没有物品，未发送丢弃请求。");
            }
            boolean wholeStack = heldOnly ? requested == 64 : requested - completed >= stack(source).method_7947();
            dropPending = session.aiRequestDrop(source, wholeStack);
            if (dropPending == null) {
                return fail("无法发送丢弃请求（请确认小号可操作、没有打开其他容器且光标为空）；已确认 " + completed + " 个。");
            }
            dropGoal = heldOnly ? dropPending.count() : requested;
            dropDeadline = ticks + CONFIRM_TICKS;
            return null;
        }

        private Outcome dropUnknown(String reason) {
            int confirmed = completed + (dropPending.result() == AltSession.DropResult.CONFIRMED ? dropPending.count() : 0);
            return fail(reason + "；丢弃任务停止，已确认 " + confirmed + "/" + dropGoal + " 个。"
                    + (confirmed == completed ? "最近一次请求结果未知，未自动重试。" : ""));
        }

        private Outcome select() {
            int selected = action.integer("slot");
            if (!session.aiSelectSlot(selected) || player.method_31548().method_67532() != selected) {
                return fail("无法切换快捷栏槽位。");
            }
            return ok("本地选中快捷栏第 " + selected + " 槽（从 0 开始）。");
        }

        private Outcome move() {
            int target = action.integer("slot");
            Predicate<class_1799> match = items(action.text("item"));
            if (match.test(stack(target))) {
                return ok("快捷栏第 " + target + " 槽已确认有目标物品。");
            }
            if (swapSlot >= 0) {
                return ticks >= swapDeadline ? fail("已尝试移动物品，但服务器未确认目标槽。") : null;
            }
            int source = find(match, 0, inventorySlots());
            return source < 0 ? fail("背包中没有目标物品。") : swap(source, target);
        }

        private Outcome plant() {
            int goal = action.integer("count");
            if (workPos != null) {
                if (world.method_22340(workPos) && !world.method_8320(workPos).method_26215()) {
                    completed++;
                    workPos = null;
                    if (completed == goal) {
                        return ok("观察到 " + completed + " 个种植位置出现方块。");
                    }
                } else if (ticks >= deadline) {
                    return fail("已尝试使用种子，但未观察到种植；已确认 " + completed + "/" + goal + " 个位置。");
                } else {
                    return null;
                }
            }
            Predicate<class_1799> match = items(action.text("item"));
            Outcome preparation = hold(match);
            if (preparation != null || !match.test(player.method_6047())) {
                return preparation;
            }
            Position p = Position.of(player);
            double yaw = Math.toRadians(player.method_36454());
            for (int distance = 1; distance <= 3; distance++) {
                class_2338 ground = new Position(p.x - Math.sin(yaw) * distance, p.y - 1, p.z + Math.cos(yaw) * distance).blockPos();
                class_2338 above = ground.method_10093(class_2350.field_11036);
                if (world.method_22340(ground) && !world.method_8320(ground).method_26215()
                        && world.method_8320(above).method_26215() && session.aiRequestBlockUse(ground, class_2350.field_11036)) {
                    workPos = above;
                    deadline = ticks + CONFIRM_TICKS;
                    return null;
                }
            }
            return fail("脚前没有够得着的空种植位置；已确认 " + completed + "/" + goal + " 个位置。");
        }

        private Outcome look() {
            float yaw = (float)action.number("yaw"), pitch = (float)action.number("pitch");
            float change = yawDelta(yaw - player.method_36454());
            float pitchChange = pitch - player.method_36455();
            if (Math.abs(change) <= 0.1F && Math.abs(pitchChange) <= 0.1F) {
                var view = AiPerception.currentCrosshair(session);
                var hit = view.getAsJsonObject("方块命中");
                var visible = view.getAsJsonObject("首个可见");
                String target = hit == null || !hit.has("方块") ? "触及范围内未命中方块"
                        : hit.get("方块").getAsString() + " " + hit.get("xyz") + "，命中面 " + hit.get("face");
                if (visible != null && visible.has("方块")) {
                    target += "；视线首先看到 " + visible.get("方块").getAsString() + " " + visible.get("xyz");
                }
                return ok("已转头。准星：" + target + "。");
            }
            session.aiLook(player.method_36454() + clamp(change, -9, 9), player.method_36455() + clamp(pitchChange, -6, 6));
            return ticks >= CONFIRM_TICKS ? fail("视角未稳定在目标朝向。") : null;
        }

        private Outcome use() {
            if (ticks == 1) {
                beforeFood = session.getFood();
                beforeCount = inventoryCount(items("all"));
                if (!session.useItem()) {
                    return fail("无法执行右键使用。");
                }
            } else if (session.getFood() != beforeFood || inventoryCount(items("all")) != beforeCount) {
                return ok("右键后观察到饥饿值或背包数量变化。");
            }
            return ticks >= CONFIRM_TICKS ? fail("已尝试右键使用，未观察到可验证的效果。") : null;
        }

        private Outcome stance(boolean crouch) {
            sneaking = crouch;
            session.setAiSneak(crouch);
            return ok(crouch ? "本地 AI 蹲伏输入已开启。" : "本地 AI 蹲伏输入已释放。");
        }

        private Outcome attack() {
            if (attackSent) {
                if (session.aiHitConfirmed()) {
                    return ok("服务器确认小号的攻击击中目标。");
                }
                return ticks >= deadline ? fail("已尝试攻击，但未观察到小号击中目标。") : null;
            }
            if (ticks > 180) {
                return fail("接近攻击目标超时。");
            }
            class_1297 entity = world.method_8469(action.integer("id"));
            if (!(entity instanceof class_1309 target) || target == player || !target.method_5805()) {
                return fail("攻击目标不在小号视野内或已死亡。");
            }
            if (!player.method_56094(target, 0.0) || !player.method_6057(target)) {
                Position here = Position.of(player);
                Position there = Position.of(target);
                return navigate(here, there, here.distance(there));
            }
            stopMotion();
            session.aiWatchAttack(target.method_5628());
            attackSent = true;
            deadline = ticks + CONFIRM_TICKS;
            return session.aiAttack(target.method_5628()) ? null : fail("无法向目标发动攻击。");
        }

        private long pvpNextHit;
        private Position pvpLastSeen;
        private boolean pvpToggle;
        private int pvpLastSeenTick;
        private int pvpRounds;

        /** 打玩家：靠近→按冷却攻击→残血先治疗，目标死了或超时就停。 */
        private String guardTarget;

        /** 护卫：饥饿优先吃东西 → 10 格内有生物就打它 → 否则跟着主人（3 格内）。 */
        private Outcome guard() {
            if (ticks > 7200) return fail("护卫超时。");
            String owner = action.text("target");
            if (owner == null || owner.isBlank()) owner = AiConfig.get().ownerName;
            // 1. 饱食度最高优先级
            if (ticks % 20 == 0) {
                if (player.method_7344().method_7586() <= 16) {
                    Outcome food = eat();
                    if (food != null && food.success()) return null;
                }
            }
            // 2. 10 格内最近的生物
            class_1309 foe = null;
            double nearest = 10.0;
            Position here = Position.of(player);
            try {
                for (class_1297 e : world.method_18112()) {
                    if (!(e instanceof class_1308 mob) || !mob.method_5805()) continue;
                    double d = here.distance(Position.of(mob));
                    if (d <= 10.0 && d < nearest) { nearest = d; foe = mob; }
                }
            } catch (Throwable ignored) {
            }
            if (foe != null) {
                double dx = foe.method_23317() - player.method_23317();
                double dz = foe.method_23321() - player.method_23321();
                double dy = (foe.method_23318() + 1.6) - (player.method_23318() + 1.6);
                float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
                float pitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
                AiInput look = new AiInput(yaw, pitch);
                if (nearest > 2.2) {
                    look.forward = true;
                    look.sprint = true;
                    directInput = true;
                    session.setAiInput(look, 1.0);
                    return null;
                }
                stopDirect();
                directInput = true;
                session.setAiInput(look, 0.35);
                if (ticks >= pvpNextHit) {
                    session.aiWatchAttack(foe.method_5628());
                    if (session.aiAttack(foe.method_5628())) {
                        pvpNextHit = ticks + (pvpToggle ? 12 : 13);
                        pvpToggle = !pvpToggle;
                    }
                }
                return null;
            }
            // 3. 跟着主人
            class_1657 master = null;
            for (class_1657 p : world.method_18456()) {
                if (p != player && p.method_5805() && owner.equalsIgnoreCase(p.method_7334().name())) { master = p; break; }
            }
            if (master == null) {
                double closest = 1e9;
                for (class_1657 p : world.method_18456()) {
                    if (p == player || !p.method_5805()) continue;
                    double d2 = here.distance(Position.of(p));
                    if (d2 < closest) { closest = d2; master = p; }
                }
            }
            if (master == null) return fail("周围没有可跟随的玩家，护卫暂停。");
            double dist = here.distance(Position.of(master));
            if (ticks % 20 == 0) System.out.println("[AI-GUARD] 主人=" + master.method_7334().name() + " 距离=" + Math.round(dist) + " 敌人=" + (foe == null ? "无" : nearest));
            if (dist > 3.0) {
                return navigate(here, Position.of(master), dist);
            }
            return null;
        }

        private Outcome pvp() {
            if (ticks > 3600) return fail("PVP 超时，没有打掉目标。");
            class_1297 found = world.method_8469(action.integer("id"));
            if (!(found instanceof class_1309 target) || target == player || !target.method_5805()) {
                if (pvpLastSeen != null && ticks - pvpLastSeenTick < 200) {
                    return navigate(Position.of(player), pvpLastSeen, Position.of(player).distance(pvpLastSeen));
                }
                return pvpRounds > 0 ? ok("目标已经倒下了。") : fail("看不到目标玩家。");
            }
            pvpLastSeen = Position.of(target);
            pvpLastSeenTick = ticks;
            double dx = target.method_23317() - player.method_23317();
            double dz = target.method_23321() - player.method_23321();
            double dy = (target.method_23318() + 1.6) - (player.method_23318() + 1.6);
            float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            float pitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
            double distance = Math.hypot(dx, dz);
            AiInput look = new AiInput(yaw, pitch);
            if (distance > 2.2) {
                look.forward = true;
                look.sprint = true;
                directInput = true;
                session.setAiInput(look, 1.0);
                return null;
            }
            stopDirect();
            directInput = true;
            session.setAiInput(look, 0.35);
            if (ticks >= pvpNextHit) {
                session.aiWatchAttack(target.method_5628());
                if (session.aiAttack(target.method_5628())) {
                    pvpRounds++;
                    pvpNextHit = ticks + (pvpToggle ? 12 : 13);
                    pvpToggle = !pvpToggle;
                }
            }
            return null;
        }

        private Outcome hunt() {
            if (teleportSeq != session.aiTeleportSequence() || session.isAiTeleportPending()) {
                return fail("小号位置被传送改变或正在传送，狩猎已停止，未确认击杀。");
            }
            if (ticks > HUNT_TICKS) return fail("狩猎超时，未确认击杀。");

            int id = action.integer("id");
            var pinned = action.huntTarget();
            boolean exact = pinned != null;
            Position here = Position.of(player);
            if (exact && !insideBoundedArea(here.x, here.z)) {
                return fail("已离开本次狩猎的维度或活动范围，未确认击杀。");
            }
            if (huntTarget != null && session.aiHuntDeathObserved(huntTarget)) return huntDeath(id);
            if (!(world.method_8469(id) instanceof class_1308 mob) || mob.method_31481()
                    || mob.method_73183() != world || (exact && (mob != pinned || !(mob instanceof class_1569) || mob.method_7325()))
                    || (huntTarget != null && mob != huntTarget)) {
                return fail("未追踪到指定生物或目标已丢失，未确认击杀。");
            }
            Position there = Position.of(mob);
            double distance = here.distance(there);
            if (!(distance <= AiPerception.ENTITY_RADIUS) || !loaded(there.blockPos())
                    || exact && !insideBoundedArea(there.x, there.z)) {
                return fail("指定生物已超出本地观察或追击范围，未确认击杀。");
            }
            if (huntTarget == null) {
                if (!mob.method_5805()) return fail("指定生物已死亡，未开始狩猎。");
                // Keep the client-world instance, not just its reusable numeric ID.
                huntTarget = mob;
                session.aiWatchHunt(mob);
            } else if (mob.method_29504()) {
                return huntDeath(id);
            }
            if (!mob.method_5805()) return fail("无法继续确认指定生物状态，未确认击杀。");

            if (!player.method_56094(mob, 0.0) || !player.method_6057(mob)) {
                return exact ? walkBounded(here, there, true) : navigate(here, there, distance);
            }
            if (exact) {
                resetBoundedWalk();
                boundedStepSince = ticks;
            } else if (directInput || pathTarget != null) {
                stopMotion();
            }
            progressPos = null;
            if (!session.aiHuntAttackReady()) return null;
            if (!session.aiHuntAttack(mob, exact)) return fail("无法攻击指定生物，未确认击杀。");
            huntAttacked = true;
            return null;
        }

        private boolean inLocalHuntRange(class_1308 mob, Position here) {
            if (mob == null || mob.method_31481() || !mob.method_5805() || mob.method_7325()
                    || mob.method_73183() != world || world.method_8469(mob.method_5628()) != mob) return false;
            Position there = Position.of(mob);
            return here.distance(there) <= AiPerception.ENTITY_RADIUS && loaded(there.blockPos())
                    && insideBoundedArea(there.x, there.z);
        }

        private Outcome huntDeath(int id) {
            return !huntAttacked ? fail("指定生物在小号出手前已死亡，未完成狩猎。")
                    : ok("已观察到狩猎目标（ID " + id + "）死亡。");
        }

        /** Null means either held now or waiting for a server-confirmed swap; the caller checks the hand. */
        private Outcome hold(Predicate<class_1799> match) {
            if (match.test(player.method_6047())) {
                return null;
            }
            if (swapSlot >= 0) {
                if (match.test(stack(swapSlot))) {
                    slot = swapSlot;
                    swapSlot = -1;
                } else {
                    return ticks >= swapDeadline ? fail("服务器未确认快捷栏移动，未继续使用物品。") : null;
                }
            } else {
                slot = find(match, 0, 9);
            }
            if (slot >= 0) {
                return session.aiSelectSlot(slot) ? null : fail("无法选择物品所在槽位。");
            }
            int from = find(match, 9, inventorySlots());
            if (from < 0) {
                return fail("背包中没有可用的目标物品。");
            }
            int free = find(class_1799::method_7960, 0, 9);
            return swap(from, free < 0 ? player.method_31548().method_67532() : free);
        }

        private Outcome swap(int from, int to) {
            if (!session.aiRequestHotbarSwap(from, to)) {
                return fail("无法移动物品（可能有其他容器或光标物品）。");
            }
            swapSlot = to;
            swapDeadline = ticks + CONFIRM_TICKS;
            return null;
        }

        private class_1799 stack(int slotIndex) {
            return player.method_31548().method_67533().get(slotIndex);
        }

        private int inventorySlots() {
            return Math.min(36, player.method_31548().method_67533().size());
        }

        private int find(Predicate<class_1799> match, int from, int to) {
            for (int i = from; i < to; i++) {
                if (match.test(stack(i))) {
                    return i;
                }
            }
            return -1;
        }

        private int inventoryCount(Predicate<class_1799> match) {
            int count = 0;
            for (int i = 0; i < inventorySlots(); i++) {
                class_1799 current = stack(i);
                if (match.test(current)) {
                    count += current.method_7947();
                }
            }
            return count;
        }
    }

    private static double toolScore(class_1799 stack, class_2680 state, class_6880<class_1887> efficiency) {
        if (state.method_29291() && !stack.method_7951(state)) return 0;
        float speed = stack.method_7924(state);
        int level = speed > 1 && efficiency != null ? class_1890.method_8225(efficiency, stack) : 0;
        return speed + (level > 0 ? level * level + 1 : 0);
    }

    private static boolean food(class_1799 stack) {
        return !stack.method_7960() && stack.method_57826(class_9334.field_50075);
    }

    private static Predicate<class_1799> items(String id) {
        if (id.equals("all")) {
            return stack -> !stack.method_7960();
        }
        String canonical = canonical(id);
        return stack -> !stack.method_7960() && canonical.equals(itemId(stack));
    }

    private static String itemId(class_1799 stack) {
        return class_7923.field_41178.method_10221(stack.method_7909()).toString();
    }

    private static String canonical(String id) {
        return id.contains(":") ? id : "minecraft:" + id;
    }

    static String defaultDrop(String block) {
        return switch (block) {
            case "minecraft:stone" -> "minecraft:cobblestone";
            case "minecraft:deepslate" -> "minecraft:cobbled_deepslate";
            case "minecraft:grass_block", "minecraft:podzol", "minecraft:mycelium" -> "minecraft:dirt";
            case "minecraft:coal_ore", "minecraft:deepslate_coal_ore" -> "minecraft:coal";
            case "minecraft:copper_ore", "minecraft:deepslate_copper_ore" -> "minecraft:raw_copper";
            case "minecraft:iron_ore", "minecraft:deepslate_iron_ore" -> "minecraft:raw_iron";
            case "minecraft:gold_ore", "minecraft:deepslate_gold_ore" -> "minecraft:raw_gold";
            case "minecraft:nether_gold_ore" -> "minecraft:gold_nugget";
            case "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore" -> "minecraft:diamond";
            case "minecraft:emerald_ore", "minecraft:deepslate_emerald_ore" -> "minecraft:emerald";
            case "minecraft:lapis_ore", "minecraft:deepslate_lapis_ore" -> "minecraft:lapis_lazuli";
            case "minecraft:redstone_ore", "minecraft:deepslate_redstone_ore" -> "minecraft:redstone";
            case "minecraft:nether_quartz_ore" -> "minecraft:quartz";
            case "minecraft:glowstone" -> "minecraft:glowstone_dust";
            case "minecraft:clay" -> "minecraft:clay_ball";
            case "minecraft:melon" -> "minecraft:melon_slice";
            case "minecraft:bookshelf" -> "minecraft:book";
            case "minecraft:sea_lantern" -> "minecraft:prismarine_crystals";
            default -> block;
        };
    }

    private static double radius(double configured, double fallback) {
        return Double.isFinite(configured) ? Math.max(0.5, Math.min(12.0, configured)) : fallback;
    }

    static float yawDelta(float delta) {
        return ((delta % 360.0F + 540.0F) % 360.0F) - 180.0F;
    }

    private static float approach(float current, float target, float speed) {
        return current + clamp(target - current, -speed, speed);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
