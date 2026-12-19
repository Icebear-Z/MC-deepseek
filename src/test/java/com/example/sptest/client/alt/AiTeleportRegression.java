package com.example.sptest.client.alt;

import com.example.sptest.client.alt.AiTeleportTransport.Kind;
import com.example.sptest.client.alt.AiTeleportTransport.Operation;
import com.example.sptest.client.alt.AiTeleportTransport.Owner;
import com.example.sptest.client.alt.AiTeleportTransport.Position;
import com.example.sptest.client.alt.AiTeleportTransport.SetHomeSend;
import com.example.sptest.client.alt.AiTeleportTransport.Status;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class AiTeleportRegression {
    private static final String WORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";
    private static final String END = "minecraft:the_end";
    private static final Position ORIGIN = new Position(WORLD, 0.5, 64, 0.5);
    private static final Position HOME = new Position(WORLD, 160.5, 65, -40.5);
    private static final Position CROSS_HOME = new Position(NETHER, 16.5, 78, -4.5);
    private static final UUID OWNER_ID = UUID.fromString("49c8deab-a656-3062-8248-6b445c9ef407");
    private static final UUID OTHER_ID = UUID.fromString("93067506-2a33-31fe-83b5-89f6502b09e2");
    private static final String ACCEPTED = "RealOwner accepted your teleport request.";
    private static final long BASELINE = 40;

    private AiTeleportRegression() {}

    public static void main(String[] args) {
        run();
        System.out.println("AI teleport regressions passed");
    }

    public static void run() {
        typedCommandsAreExclusive();
        setHomeSendsOnceWithoutWaitingAndReturnStillNeedsLanding();
        setHomeSendFailureIsSynchronous();
        homeRequiresMatchingCorrection();
        tpaRequiresAcceptanceCorrectionAndOwner();
        tpaCanMatchLateTrackedOwnerWithinWindow();
        tpaCannotReuseUnrelatedOrStaleLanding();
        expectedDimensionChangeKeepsOnlyOwnConnection();
        tpaDimensionTransitionNeedsPriorAcceptance();
        unexpectedRespawnAndDeathCancel();
        denialTimeoutAndCancellationAreDistinct();
        sendFailureIsUnconfirmed();
    }

    private static void typedCommandsAreExclusive() {
        var f = new Fixture();
        check(f.setHome("home\ntpa owner") == SetHomeSend.BLOCKED, "must reject command injection");
        check(f.start(Kind.TPA, "a b", OWNER_ID, null) == null, "must reject malformed player name");
        check(f.start(Kind.HOME, "warehouse", null, new Position(WORLD, Double.NaN, 0, 0)) == null,
                "must reject nonfinite destinations");
        check(f.start(Kind.HOME, "warehouse", null, ORIGIN) == null, "already at home cannot prove travel");
        Operation op = f.start(Kind.HOME, "warehouse", null, HOME);
        check(f.commands.equals(List.of("home warehouse")), "must send exactly one fixed home command");
        check(f.start(Kind.TPA, "RealOwner", OWNER_ID, null) == null, "second command must be refused");
        check(f.setHome("jj_warehouse") == SetHomeSend.BLOCKED, "sethome must respect pending travel");
        expect(Status.PENDING, op, "sending does not confirm");
        check(f.commands.size() == 1, "busy or invalid starts must not send");
    }

    private static void setHomeSendsOnceWithoutWaitingAndReturnStillNeedsLanding() {
        var f = new Fixture();
        f.transport.manualCommand("essentials:sethome manual_place");
        check(f.transport.sendSetHome("jj_warehouse", f.connection, HOME, f.commands::add) == SetHomeSend.SENT,
                "local send completes immediately without plugin feedback or a quiet window");
        check(f.commands.equals(List.of("sethome jj_warehouse")), "must send exactly one fixed sethome command");
        check(f.transport.pendingOperation() == null && !f.transport.isLoading(f.connection), "sethome creates no pending travel");

        // Return from ORIGIN to the recorded intended stand. Only a verified landing confirms it.
        Operation op = f.start(Kind.HOME, "jj_warehouse", null, HOME);
        check(f.commands.equals(List.of("sethome jj_warehouse", "home jj_warehouse")), "return can send without a setup reply");
        expect(Status.PENDING, op, "return still needs evidence");
        var wrongLanding = new Position(WORLD, 40, 64, -12);
        f.correct(ORIGIN, wrongLanding, true, null);
        expect(Status.PENDING, op, "wrong landing cannot verify return");
        f.correct(wrongLanding, HOME, true, null);
        expect(Status.CONFIRMED, op, "fresh matching landing verifies return without plugin messages");
        check(f.transport.isCurrent(op, f.connection, HOME), "matching landing remains current");
    }

    private static void setHomeSendFailureIsSynchronous() {
        var f = new Fixture();
        var result = f.transport.sendSetHome("jj_warehouse", f.connection, HOME, command -> {
            f.commands.add(command);
            throw new IllegalStateException("uncertain send");
        });
        check(result == SetHomeSend.SEND_FAILED, "send exception is reported immediately");
        check(f.commands.equals(List.of("sethome jj_warehouse")), "send exception does not retry");
        check(f.transport.pendingOperation() == null, "send exception leaves no operation waiting for feedback");
    }

    private static void homeRequiresMatchingCorrection() {
        var f = new Fixture();
        Operation op = f.start(Kind.HOME, "jj_warehouse", null, HOME);
        f.message("Teleporting to jj_warehouse.");
        f.message("Home 'jj_warehouse' set.");
        f.transport.correction(f.connection, BASELINE, ORIGIN, HOME, true, null);
        f.correct(ORIGIN, HOME, false, null);
        f.correct(ORIGIN, CROSS_HOME, true, null);
        f.correct(new Position(WORLD, 159.8, 65, -40.5), HOME, true, null);
        f.correct(ORIGIN, new Position(WORLD, 90, 64, -20), true, null);
        expect(Status.PENDING, op, "text, stale, relative, wrong dimension and small/wrong corrections do not confirm");
        f.correct(ORIGIN, HOME, true, null);
        expect(Status.CONFIRMED, op, "fresh absolute correction near stored destination confirms");
        check(HOME.equals(op.position()), "actual correction position is retained");
        f.correct(HOME, ORIGIN, true, null);
        check(!f.transport.isCurrent(op, f.connection, HOME), "a later correction away retires the landing receipt");
    }

    private static void tpaRequiresAcceptanceCorrectionAndOwner() {
        var f = new Fixture();
        Operation op = f.start(Kind.TPA, "RealOwner", OWNER_ID, null);
        check(f.commands.equals(List.of("tpa RealOwner")), "must send one fixed owner request");
        f.message("Request sent to RealOwner.");
        f.message("Teleport request accepted.");
        f.message("OtherPlayer accepted your teleport request.");
        f.correct(ORIGIN, HOME, true, owner(HOME));
        expect(Status.PENDING, op, "near owner with generic or other-player message is insufficient");
        f.message(ACCEPTED);
        f.transport.tick(f.connection, HOME, new Owner("RealOwner", OTHER_ID, HOME));
        expect(Status.PENDING, op, "same-name entity with wrong UUID cannot confirm");
        f.transport.tick(f.connection, HOME, owner(HOME));
        expect(Status.CONFIRMED, op, "same verified owner, exact accept reply and true landing confirm");

        f = new Fixture();
        op = f.start(Kind.TPA, "RealOwner", null, null);
        f.message("RealOwner自动接受了你的传送请求。");
        f.correct(ORIGIN, HOME, true, new Owner("RealOwner123", OWNER_ID, HOME));
        expect(Status.PENDING, op, "owner matching must reject a name prefix");
        f.correct(ORIGIN, HOME, true, owner(HOME));
        expect(Status.CONFIRMED, op, "a trusted name alone can resolve to an exact tracked profile");
    }

    private static void tpaCanMatchLateTrackedOwnerWithinWindow() {
        var f = new Fixture();
        Operation op = f.start(Kind.TPA, "RealOwner", OWNER_ID, null);
        f.message(ACCEPTED);
        f.correct(ORIGIN, HOME, true, null);
        expect(Status.PENDING, op, "owner entity can be tracked after correction");
        f.transport.tick(f.connection, HOME, owner(CROSS_HOME));
        expect(Status.PENDING, op, "owner in wrong dimension is insufficient");
        f.advance(2);
        f.transport.tick(f.connection, HOME, owner(HOME));
        expect(Status.CONFIRMED, op, "new tracking confirms while still at the verified landing");
    }

    private static void tpaCannotReuseUnrelatedOrStaleLanding() {
        var f = new Fixture();
        Operation op = f.start(Kind.TPA, "RealOwner", OWNER_ID, null);
        f.message(ACCEPTED);
        f.correct(ORIGIN, HOME, true, owner(ORIGIN));
        f.transport.tick(f.connection, HOME, owner(HOME));
        expect(Status.PENDING, op, "owner already known to be far cannot later walk into a wrong landing");
        f.correct(ORIGIN, HOME, true, null);
        f.advance(4);
        f.transport.tick(f.connection, HOME, owner(HOME));
        expect(Status.PENDING, op, "owner cannot reuse a stale correction");
        f.correct(ORIGIN, HOME, true, null);
        f.correct(HOME, HOME, true, null);
        f.transport.tick(f.connection, HOME, owner(HOME));
        expect(Status.PENDING, op, "a new ordinary correction retires the earlier arrival candidate");
    }

    private static void expectedDimensionChangeKeepsOnlyOwnConnection() {
        var f = new Fixture();
        Operation op = f.start(Kind.HOME, "jj_warehouse", null, CROSS_HOME);
        f.respawn(WORLD, NETHER, true);
        check(f.transport.isLoading(f.connection), "expected same connection dimension change may load");
        expect(Status.PENDING, op, "respawn alone does not confirm");
        f.correct(ORIGIN, CROSS_HOME, true, null);
        expect(Status.CONFIRMED, op, "matching new-world absolute correction confirms");
        check(!f.transport.isLoading(f.connection), "loading ends at position receipt");
        f.respawn(NETHER, NETHER, false);
        check(!f.transport.isCurrent(op, f.connection, CROSS_HOME), "later respawn retires confirmed receipt");

        f = new Fixture();
        op = f.start(Kind.HOME, "jj_warehouse", null, CROSS_HOME);
        f.respawn(WORLD, NETHER, true);
        f.transport.correction(new Object(), BASELINE + 5, ORIGIN, CROSS_HOME, true, null);
        expect(Status.CANCELLED, op, "new connection cannot consume old request");
    }

    private static void tpaDimensionTransitionNeedsPriorAcceptance() {
        var f = new Fixture();
        Operation op = f.start(Kind.TPA, "RealOwner", OWNER_ID, null);
        f.respawn(WORLD, NETHER, true);
        expect(Status.CANCELLED, op, "an unrelated dimension change cannot follow a sent-only TPA");

        f = new Fixture();
        op = f.start(Kind.TPA, "RealOwner", OWNER_ID, null);
        f.message(ACCEPTED);
        f.respawn(WORLD, NETHER, true);
        check(f.transport.isLoading(f.connection), "accepted TPA can provisionally load the destination");
        f.correct(ORIGIN, CROSS_HOME, true, owner(CROSS_HOME));
        expect(Status.CONFIRMED, op, "cross-world TPA still requires new owner-matched correction");
    }

    private static void unexpectedRespawnAndDeathCancel() {
        var f = new Fixture();
        Operation op = f.start(Kind.HOME, "jj_warehouse", null, CROSS_HOME);
        f.respawn(WORLD, END, true);
        expect(Status.CANCELLED, op, "wrong dimension cannot rebind");

        f = new Fixture();
        op = f.start(Kind.HOME, "jj_warehouse", null, CROSS_HOME);
        f.respawn(WORLD, NETHER, false);
        expect(Status.CANCELLED, op, "death cannot rebind even when dimension matches");

        f = new Fixture();
        op = f.start(Kind.HOME, "jj_warehouse", null, HOME);
        f.respawn(WORLD, WORLD, true);
        f.correct(ORIGIN, HOME, true, null);
        expect(Status.CANCELLED, op, "same-dimension respawn never confirms travel");

        f = new Fixture();
        op = f.start(Kind.HOME, "jj_warehouse", null, CROSS_HOME);
        f.respawn(WORLD, NETHER, true);
        f.correct(ORIGIN, new Position(NETHER, 95, 64, 107), true, null);
        expect(Status.UNCONFIRMED, op, "wrong first landing cannot be replaced following cross-world load");

        f = new Fixture();
        op = f.start(Kind.HOME, "jj_warehouse", null, CROSS_HOME);
        f.transport.respawn(f.connection, BASELINE, WORLD, NETHER, true);
        expect(Status.CANCELLED, op, "queued pre-send respawn is a boundary, never expected evidence");
    }

    private static void denialTimeoutAndCancellationAreDistinct() {
        var f = new Fixture();
        Operation op = f.start(Kind.TPA, "RealOwner", OWNER_ID, null);
        f.message("RealOwner拒绝了你的传送请求。");
        expect(Status.REJECTED, op, "named explicit denial is terminal");

        f = new Fixture();
        op = f.start(Kind.TPA, "RealOwner", OWNER_ID, null);
        f.message("Request sent to RealOwner.");
        f.advance(61);
        f.message(ACCEPTED);
        f.correct(ORIGIN, HOME, true, owner(HOME));
        expect(Status.UNCONFIRMED, op, "late evidence cannot make an expired request succeed");
        check(f.commands.size() == 1, "timeout must never retry");

        f = new Fixture();
        op = f.start(Kind.TPA, "RealOwner", OWNER_ID, null);
        f.transport.manualCommand("spawn");
        f.message(ACCEPTED);
        f.correct(ORIGIN, HOME, true, owner(HOME));
        expect(Status.CANCELLED, op, "late acceptance after manual command cannot resume delivery");
        check(f.start(Kind.TPA, "RealOwner", OWNER_ID, null) == null, "abandoned request blocks an overlapping new TPA");

        f = new Fixture();
        op = f.start(Kind.HOME, "jj_warehouse", null, CROSS_HOME);
        f.respawn(WORLD, NETHER, true);
        f.advance(16);
        check(!f.transport.isLoading(f.connection), "dimension loading expires without packets");
        expect(Status.UNCONFIRMED, op, "expired loading has a terminal outcome");
    }

    private static void sendFailureIsUnconfirmed() {
        var f = new Fixture();
        Operation op = f.transport.start(Kind.HOME, "jj_warehouse", null, f.connection, ORIGIN, HOME, BASELINE,
                command -> { throw new IllegalStateException("uncertain send"); });
        expect(Status.UNCONFIRMED, op, "transport exception leaves unknown outcome without success");
    }

    private static Owner owner(Position position) {
        return new Owner("RealOwner", OWNER_ID, position);
    }

    private static void expect(Status status, Operation op, String reason) {
        check(op != null && op.status() == status, reason + " (expected " + status + ", got " + (op == null ? null : op.status()) + ")");
        if (status != Status.CONFIRMED) check(op.position() == null, "unconfirmed operation has no landing");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Fixture {
        final Object connection = new Object();
        final List<String> commands = new ArrayList<>();
        long now;
        long sequence = BASELINE;
        final AiTeleportTransport transport = new AiTeleportTransport(() -> now);

        Operation start(Kind kind, String target, UUID owner, Position home) {
            return transport.start(kind, target, owner, connection, ORIGIN, home, sequence, commands::add);
        }

        SetHomeSend setHome(String target) {
            return transport.sendSetHome(target, connection, ORIGIN, commands::add);
        }

        void message(String text) {
            transport.gameMessage(connection, ++sequence, text);
        }

        void correct(Position before, Position landing, boolean absolute, Owner owner) {
            transport.correction(connection, ++sequence, before, landing, absolute, owner);
        }

        void respawn(String from, String to, boolean keepAlive) {
            transport.respawn(connection, ++sequence, from, to, keepAlive);
        }

        void advance(long seconds) {
            now += TimeUnit.SECONDS.toNanos(seconds);
        }
    }
}
