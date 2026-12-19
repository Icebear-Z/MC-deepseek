package com.example.sptest.client.alt;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

/** One outstanding travel command with evidence scoped to its own connection and send window. */
public final class AiTeleportTransport {
    public enum Kind { HOME, TPA }
    public enum Status { PENDING, CONFIRMED, REJECTED, UNCONFIRMED, CANCELLED }
    public enum SetHomeSend { BLOCKED, SENT, SEND_FAILED }

    public record Position(String dimension, double x, double y, double z) {
        boolean valid() {
            return dimension != null && !dimension.isBlank()
                    && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
        }

        boolean within(Position other, double radius) {
            if (other == null || !valid() || !other.valid() || !dimension.equals(other.dimension)) return false;
            double dx = x - other.x;
            double dy = y - other.y;
            double dz = z - other.z;
            return dx * dx + dy * dy + dz * dz <= radius * radius;
        }
    }

    private record Outcome(Status status, Position position, String detail) {}

    public static final class Operation {
        private final Kind kind;
        private final String target;
        private final UUID ownerUuid;
        private final Object connection;
        private final Position origin;
        private final Position home;
        private final long baseline;
        private final long issuedAt;
        private final long deadline;
        private String expectedDimension;
        private boolean loading;
        private boolean ownerAccepted;
        private Position arrival;
        private long arrivalAt;
        private volatile Outcome outcome = new Outcome(Status.PENDING, null, "等待服务器确认");

        private Operation(Kind kind, String target, UUID ownerUuid, Object connection, Position origin,
                          Position home, long baseline, long issuedAt, long deadline) {
            this.kind = kind;
            this.target = target;
            this.ownerUuid = ownerUuid;
            this.connection = connection;
            this.origin = origin;
            this.home = home;
            this.baseline = baseline;
            this.issuedAt = issuedAt;
            this.deadline = deadline;
            this.expectedDimension = origin.dimension();
        }

        public Kind kind() { return kind; }
        public Status status() { return outcome.status(); }
        public Position position() { return outcome.position(); }
        public String detail() { return outcome.detail(); }
    }

    record Owner(String name, UUID uuid, Position position) {}

    private static final Pattern HOME_NAME = Pattern.compile("[A-Za-z0-9_]{1,32}");
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final long HOME_WINDOW = TimeUnit.SECONDS.toNanos(15);
    private static final long TPA_WINDOW = TimeUnit.SECONDS.toNanos(60);
    private static final long TPA_ABANDONED_WINDOW = TimeUnit.SECONDS.toNanos(120);
    private static final long OWNER_TRACKING_WINDOW = TimeUnit.SECONDS.toNanos(3);
    private static final double MIN_TRAVEL = 2.0;
    private static final double HOME_RADIUS = 3.0;
    private static final double OWNER_RADIUS = 4.0;
    private static final double ARRIVAL_DRIFT = 2.0;

    private final LongSupplier clock;
    private final long[] retryAfter = new long[Kind.values().length];
    private Operation latest;

    AiTeleportTransport(LongSupplier clock) {
        this.clock = clock;
        java.util.Arrays.fill(this.retryAfter, clock.getAsLong());
    }

    /** Shares the pending-travel gate without opening a receipt or feedback window. */
    synchronized SetHomeSend sendSetHome(String target, Object connection, Position origin, Consumer<String> send) {
        if (pendingOperation() != null || connection == null || origin == null || !origin.valid()
                || target == null || !HOME_NAME.matcher(target).matches()) return SetHomeSend.BLOCKED;
        latest = null;
        try {
            send.accept("sethome " + target);
            return SetHomeSend.SENT;
        } catch (RuntimeException failure) {
            return SetHomeSend.SEND_FAILED;
        }
    }

    synchronized Operation start(Kind kind, String target, UUID ownerUuid, Object connection, Position origin,
                                 Position home, long baseline, Consumer<String> send) {
        expire();
        long now = clock.getAsLong();
        if (pending() != null || now - retryAfter[kind.ordinal()] < 0 || connection == null
                || origin == null || !origin.valid() || target == null) return null;
        if (!(kind == Kind.TPA ? PLAYER_NAME : HOME_NAME).matcher(target).matches()) return null;
        if (kind == Kind.HOME && (home == null || !home.valid() || origin.within(home, HOME_RADIUS))) return null;
        long window = kind == Kind.HOME ? HOME_WINDOW : TPA_WINDOW;
        Operation op = new Operation(kind, target, ownerUuid, connection, origin, home, baseline, now, now + window);
        latest = op;
        try {
            send.accept(kind.name().toLowerCase(Locale.ROOT) + " " + target);
        } catch (RuntimeException failure) {
            finish(op, Status.UNCONFIRMED, null, "命令发送结果未知");
        }
        return op;
    }

    synchronized void gameMessage(Object connection, long packetSequence, String text) {
        Operation op = observe(connection, packetSequence);
        if (op == null || text == null || text.length() > 256) return;
        String line = text.strip().toLowerCase(Locale.ROOT);
        String target = op.target.toLowerCase(Locale.ROOT);
        switch (op.kind) {
            case HOME -> {
                if (matches(line, "home " + target + " doesn't exist!", "home '" + target + "' does not exist.",
                        "家" + target + "不存在！")) {
                    finish(op, Status.REJECTED, null, "服务器报告找不到该家点");
                }
            }
            case TPA -> {
                if (matches(line, target + " accepted your teleport request.",
                        target + " accepted your teleport request automatically.",
                        target + "接受了你的传送请求。", target + "自动接受了你的传送请求。")) {
                    op.ownerAccepted = true;
                } else if (matches(line, target + " denied your teleport request.",
                        "your teleport request to " + target + " was cancelled.",
                        target + "拒绝了你的传送请求。", "你发送给" + target + "的传送请求已经取消。")) {
                    finish(op, Status.REJECTED, null, "服务器报告主人拒绝或取消了传送请求");
                }
            }
        }
    }

    synchronized void respawn(Object connection, long packetSequence, String from, String to, boolean aliveAndKeepsData) {
        Operation op = inConnection(connection);
        if (op == null) {
            if (latest != null && latest.status() == Status.CONFIRMED) cancel("传送确认后的世界发生变化");
            return;
        }
        if (packetSequence <= op.baseline) {
            finish(op, Status.CANCELLED, null, "发送命令时小号已在切换世界");
            return;
        }
        boolean dimensionChange = from != null && to != null && !from.equals(to) && from.equals(op.origin.dimension());
        boolean expected = op.kind == Kind.HOME ? op.home.dimension().equals(to) : op.ownerAccepted;
        if (!aliveAndKeepsData || !dimensionChange || op.loading || !expected) {
            finish(op, Status.CANCELLED, null, "死亡重生或非预期的维度切换");
            return;
        }
        op.expectedDimension = to;
        op.loading = true;
        op.arrival = null;
    }

    synchronized void correction(Object connection, long packetSequence, Position before, Position landing,
                                 boolean absolute, Owner ownerAtLanding) {
        Operation op = observe(connection, packetSequence);
        if (op == null) {
            if (latest != null && latest.status() == Status.CONFIRMED
                    && packetSequence > latest.baseline && !matchesReceipt(latest, connection, landing)) {
                cancel("传送确认后的服务器位置发生变化");
            }
            return;
        }
        boolean afterRespawn = op.loading;
        op.loading = false;
        op.arrival = null; // Do not reuse a landing once another correction arrives.
        if (landing == null || !landing.valid() || !op.expectedDimension.equals(landing.dimension()) || !absolute) {
            if (afterRespawn) finish(op, Status.UNCONFIRMED, null, "维度切换后没有可确认的传送落点");
            return;
        }
        if (!afterRespawn && (before == null || !landing.dimension().equals(before.dimension())
                || before.within(landing, MIN_TRAVEL) || op.origin.within(landing, MIN_TRAVEL))) return;
        if (op.kind == Kind.HOME) {
            if (landing.within(op.home, HOME_RADIUS)) {
                finish(op, Status.CONFIRMED, landing, "服务器位置已匹配登记的家点");
            } else if (afterRespawn) {
                finish(op, Status.UNCONFIRMED, null, "传送落点不在登记家点附近");
            }
        } else if (ownerAtLanding == null || (matchesOwner(op, ownerAtLanding)
                && landing.within(ownerAtLanding.position(), OWNER_RADIUS))) {
            op.arrival = landing;
            op.arrivalAt = clock.getAsLong();
            confirmTpa(op, landing, ownerAtLanding);
        } else if (afterRespawn) {
            finish(op, Status.UNCONFIRMED, null, "传送落点不在已验证主人附近");
        }
    }

    synchronized void tick(Object connection, Position current, Owner owner) {
        Operation op = inConnection(connection);
        if (op != null && !op.loading && op.kind == Kind.TPA) {
            confirmTpa(op, current, owner);
        }
    }

    private void confirmTpa(Operation op, Position current, Owner owner) {
        if (op.arrival == null) return;
        if (clock.getAsLong() - op.arrivalAt >= OWNER_TRACKING_WINDOW || !op.arrival.within(current, ARRIVAL_DRIFT)) {
            op.arrival = null;
        } else if (op.ownerAccepted && matchesOwner(op, owner)
                && op.arrival.within(owner.position(), OWNER_RADIUS) && current.within(owner.position(), OWNER_RADIUS)) {
            finish(op, Status.CONFIRMED, op.arrival, "服务器位置已匹配已验证主人");
        }
    }

    private static boolean matchesOwner(Operation op, Owner owner) {
        return owner != null && owner.uuid() != null && op.target.equalsIgnoreCase(owner.name())
                && (op.ownerUuid == null || op.ownerUuid.equals(owner.uuid()));
    }

    synchronized Operation pendingOperation() {
        expire();
        return pending();
    }

    synchronized String pendingOwnerName() {
        Operation op = pendingOperation();
        return op != null && op.kind == Kind.TPA ? op.target : null;
    }

    synchronized boolean isLoading(Object connection) {
        Operation op = inConnection(connection);
        return op != null && op.loading;
    }

    synchronized boolean isCurrent(Operation op, Object connection, Position position) {
        return op != null && op == latest && op.status() == Status.CONFIRMED && matchesReceipt(op, connection, position);
    }

    private static boolean matchesReceipt(Operation op, Object connection, Position position) {
        return op.connection == connection && op.position().within(position, ARRIVAL_DRIFT);
    }

    synchronized void cancel(String detail) {
        Operation op = pending();
        if (op != null) finish(op, Status.CANCELLED, null, detail);
        latest = null;
    }

    synchronized void manualCommand(String command) {
        cancel("手动命令中断了传送确认");
        String verb = command.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        verb = verb.substring(verb.lastIndexOf(':') + 1);
        long now = clock.getAsLong();
        // Block late feedback from known overlapping manual commands, including namespaced forms.
        switch (verb) {
            case "home", "ehome", "homes" -> retire(Kind.HOME, now + HOME_WINDOW);
            case "tpa", "etpa", "tpask", "call", "tpahere", "etpahere" -> retire(Kind.TPA, now + TPA_ABANDONED_WINDOW);
            default -> { }
        }
    }

    private Operation observe(Object connection, long packetSequence) {
        Operation op = inConnection(connection);
        return op != null && packetSequence > op.baseline ? op : null;
    }

    private Operation inConnection(Object connection) {
        Operation op = pendingOperation();
        if (op != null && op.connection != connection) {
            finish(op, Status.CANCELLED, null, "服务器连接已更换");
            return null;
        }
        return op;
    }

    private Operation pending() {
        return latest != null && latest.status() == Status.PENDING ? latest : null;
    }

    private void expire() {
        Operation op = pending();
        if (op != null && clock.getAsLong() - op.deadline >= 0) {
            finish(op, Status.UNCONFIRMED, null, "在等待时间内未收到足够的服务器证据");
        }
    }

    private void finish(Operation op, Status status, Position position, String detail) {
        if (status == Status.UNCONFIRMED || status == Status.CANCELLED) {
            retire(op.kind, op.kind == Kind.TPA ? op.issuedAt + TPA_ABANDONED_WINDOW : op.deadline);
        }
        op.outcome = new Outcome(status, position, detail);
    }

    private void retire(Kind kind, long until) {
        int index = kind.ordinal();
        if (until - retryAfter[index] > 0) retryAfter[index] = until;
    }

    private static boolean matches(String line, String... allowed) {
        for (String candidate : allowed) if (line.equals(candidate)) return true;
        return false;
    }
}
