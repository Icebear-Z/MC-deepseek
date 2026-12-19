package com.example.sptest.client.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/** Standalone store regression. Uses only temporary files and never loads the Fabric singleton. */
public final class AiMemoryRegression {
    private static final AiMemory.Identity OWNER_ALT = new AiMemory.Identity("Owner123", "WhaleBot");
    private static final AiMemory.Identity OTHER_OWNER = new AiMemory.Identity("Other123", "WhaleBot");
    private static final AiMemory.Identity OTHER_ALT = new AiMemory.Identity("Owner123", "SecondBot");
    private static final AiMemory.Scope OVERWORLD = new AiMemory.Scope("Play.Example.COM.", "minecraft:overworld");
    private static final AiMemory.Scope NETHER = new AiMemory.Scope("play.example.com:25565", "minecraft:the_nether");
    private static final AiMemory.Scope OTHER_SERVER = new AiMemory.Scope("play.example.com:25566", "minecraft:overworld");
    private static final AiMemory.Position FIRST = new AiMemory.Position(-1, 64, -8);
    private static final AiMemory.Position SECOND = new AiMemory.Position(0, 64, -8);
    private static final AiMemory.Position STAND = new AiMemory.Position(-1, 64, -6);
    private static final Instant OBSERVED = Instant.parse("2026-01-03T02:03:04.123Z");

    public static void main(String[] args) throws IOException {
        Path directory = Files.createTempDirectory("sptest-ai-memory-regression-");
        try {
            normalizedScope();
            teachings(directory.resolve("teachings.json"));
            snapshots(directory.resolve("snapshots.json"));
            warehouses(directory.resolve("warehouses.json"));
            warehouseRegistrationAfterSend(directory.resolve("sent-warehouse").resolve("memory.json"));
            journal(directory.resolve("journal.json"));
            malformedDocuments(directory);
            failedWrite(directory.resolve("missing-parent"));
            System.out.println("AI memory regressions passed (8 groups)");
        } finally {
            try (var files = Files.walk(directory)) {
                for (Path file : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(file);
            }
        }
    }

    private static void normalizedScope() {
        check(OVERWORLD.equals(new AiMemory.Scope(" play.example.com:25565 ", "MINECRAFT:OVERWORLD")),
                "DNS spelling, default port, and dimension normalize");
        check(!OVERWORLD.equals(NETHER) && !OVERWORLD.equals(OTHER_SERVER), "dimension and port remain distinct");
        check(AiMemory.Scope.of("2001:db8::1", 25565, "minecraft:overworld")
                .equals(new AiMemory.Scope("[2001:0DB8:0:0:0:0:0:1]", "minecraft:overworld")), "IPv6 literals normalize");
    }

    private static void teachings(Path file) {
        AiMemory memory = new AiMemory(file);
        check(!Files.exists(file), "opening an empty diary does not create a file");
        for (String secret : List.of("密码是 demo-value", "My API key is demo-value", "ｐａｓｓｗｏｒｄ：测试",
                "keep ghp_0123456789 in a box", "please /login demo-value", "keep https://owner:demo@play.example.com", "line\nbreak")) {
            check(memory.teach(OWNER_ALT, secret).isEmpty(), "reject unsafe teaching");
        }
        check(!Files.exists(file), "rejected teaching did not create a file");
        var taught = memory.teach(OWNER_ALT, "  北仓库放圆石  ").orElseThrow();
        check(memory.teach(new AiMemory.Identity("owner123", "WHALEBOT"), "北仓库放圆石").orElseThrow().id().equals(taught.id()),
                "duplicate text keeps its ID and account names normalize");
        check(memory.teach(OTHER_OWNER, "主人乙喜欢橡木").isPresent(), "another owner can teach their own facts");
        check(memory.teach(OTHER_ALT, "次号先存铁锭").isPresent(), "another alt has its own teaching partition");
        AiMemory restarted = new AiMemory(file);
        check(restarted.teachings(OWNER_ALT, "从仓库取圆石", 2).equals(List.of(taught)), "UTF-8 teaching survives reload and matches query");
        check(restarted.teachings(OTHER_OWNER, "圆石", 10).isEmpty(), "owner query cannot read other owner facts");
        check(restarted.diary(OTHER_ALT).teachings().size() == 1, "offline diary reflects isolated alt");
        check(!restarted.removeTeaching(OTHER_OWNER, taught.id()) && !restarted.removeTeaching(OTHER_ALT, taught.id()),
                "cross-owner or cross-alt ID cannot delete teaching");
        check(restarted.removeTeaching(OWNER_ALT, taught.id()), "owner deletes a single teaching");
        check(new AiMemory(file).diary(OWNER_ALT).teachings().isEmpty(), "deletion survives reload");
        check(new AiMemory(file).diary(OTHER_OWNER).teachings().size() == 1, "deletion leaves the other owner intact");
    }

    private static void snapshots(Path file) {
        AiMemory memory = new AiMemory(file);
        var original = snapshot(SECOND, FIRST, "minecraft:cobblestone", "圆石", 3);
        check(memory.rememberContainer(OWNER_ALT, OVERWORLD, SECOND, original), "accept confirmed double chest from either half");
        original.getAsJsonArray("内容").get(0).getAsJsonObject().addProperty("数量", 45);
        AiMemory restarted = new AiMemory(file);
        var observed = restarted.container(OWNER_ALT, OVERWORLD, SECOND).orElseThrow();
        check(observed.position().equals(FIRST) && observed.time() == OBSERVED.toEpochMilli(), "canonical coordinates and confirmation time survive reload");
        check(observed.snapshot().equals(snapshot(SECOND, FIRST, "minecraft:cobblestone", "圆石", 3)), "snapshot and contents preserved unchanged");
        observed.snapshot().remove("内容");
        check(restarted.container(OWNER_ALT, OVERWORLD, FIRST).orElseThrow().snapshot().has("内容"), "snapshot copies protect store");
        check(restarted.rememberContainer(OWNER_ALT, OVERWORLD, FIRST, snapshot(FIRST, SECOND, "minecraft:cobblestone", "圆石", 8)),
                "opening the other half updates the same target");
        check(restarted.containers(OWNER_ALT, OVERWORLD, "圆石", 10).size() == 1, "one record and searchable contents");
        check(restarted.rememberContainer(OWNER_ALT, NETHER, FIRST, snapshot(FIRST, null, "minecraft:obsidian", "黑曜石", 2)),
                "same coordinates in a different dimension have a separate snapshot");
        check(restarted.rememberContainer(OWNER_ALT, OTHER_SERVER, FIRST, snapshot(FIRST, null, "minecraft:oak_log", "橡木原木", 2)),
                "same coordinates on another server have a separate snapshot");
        check(restarted.containers(OWNER_ALT, OVERWORLD, "黑曜石", 10).isEmpty(), "same-dimension search is scoped");
        check(restarted.serverContainers(OWNER_ALT, OVERWORLD, "黑曜石", 10).getFirst().scope().equals(NETHER), "server search crosses dimensions");
        check(restarted.serverContainers(OWNER_ALT, OVERWORLD, "橡木", 10).isEmpty(), "server search does not cross ports");
        check(restarted.container(OTHER_OWNER, OVERWORLD, FIRST).isEmpty() && restarted.diary(OTHER_ALT).containers().isEmpty(),
                "exact address and diary remain owner-and-alt scoped");
        check(!restarted.rememberContainer(OWNER_ALT, OVERWORLD, STAND, snapshot(FIRST, SECOND, "minecraft:cobblestone", "圆石", 3)),
                "snapshot position must match a confirmed half");
    }

    private static void warehouses(Path file) throws IOException {
        AiMemory memory = new AiMemory(file);
        check(memory.canRegisterWarehouse(OWNER_ALT, OVERWORLD, "North Vault"), "unused valid alias has registration capacity");
        check(!memory.canRegisterWarehouse(OWNER_ALT, OVERWORLD, "/North Vault"), "invalid alias fails registration preflight");
        check(!memory.rememberWarehouse(OWNER_ALT, OVERWORLD, "North Vault", FIRST, null), "alias requires a confirmed container");
        check(memory.rememberContainer(OWNER_ALT, OVERWORLD, FIRST, snapshot(FIRST, SECOND, "minecraft:cobblestone", "圆石", 3)), "observe warehouse chest");
        check(!memory.rememberWarehouse(OWNER_ALT, OVERWORLD, "North Vault", FIRST, "wh_north"), "alias cannot refer to an unconfirmed home");
        check(memory.rememberHome(OWNER_ALT, NETHER, "wh_wrong", STAND), "confirm different-dimension home");
        check(!memory.rememberWarehouse(OWNER_ALT, OVERWORLD, "North Vault", FIRST, "wh_wrong"), "warehouse and home dimensions must match");
        check(memory.rememberHome(OWNER_ALT, OVERWORLD, "wh_north", STAND), "confirm home near warehouse");
        check(!memory.rememberHome(OWNER_ALT, NETHER, "WH_NORTH", FIRST), "command name cannot be reassigned across dimensions on one server");
        check(!memory.rememberHome(OWNER_ALT, OVERWORLD, "wh_north", SECOND), "confirmed home cannot be moved silently");
        check(memory.rememberWarehouse(OWNER_ALT, OVERWORLD, "North Vault", SECOND, "WH_NORTH"), "alias can bind opposite chest half and confirmed home");
        AiMemory restarted = new AiMemory(file);
        var saved = restarted.warehouse(OWNER_ALT, NETHER, "  nOrTh   VAULT ").orElseThrow();
        check(saved.alias().equals("North Vault") && saved.scope().equals(OVERWORLD) && saved.containerPosition().equals(FIRST),
                "unique cross-dimension alias resolves with original display case and canonical coordinates");
        check(restarted.home(OWNER_ALT, saved.scope(), saved.homeName()).orElseThrow().position().equals(STAND), "confirmed home survives reload");
        check(restarted.homes(OWNER_ALT, NETHER, 20).stream().noneMatch(home -> home.name().equals(saved.homeName())), "home list is dimension scoped");
        check(restarted.warehouse(OWNER_ALT, OTHER_SERVER, "North Vault").isEmpty(), "aliases never cross servers");
        check(restarted.warehouse(OTHER_ALT, OVERWORLD, "North Vault").isEmpty(), "aliases never cross account pairs");
        check(restarted.warehouses(OWNER_ALT, NETHER, "north", 5).isEmpty(), "dimension search excludes same-server warehouses in other dimensions");
        check(restarted.serverWarehouses(OWNER_ALT, NETHER, "north", 5).equals(List.of(saved)), "server search matches aliases across dimensions");
        check(restarted.serverWarehouses(OWNER_ALT, OTHER_SERVER, "north", 5).isEmpty()
                && restarted.serverWarehouses(OTHER_ALT, OVERWORLD, "north", 5).isEmpty(), "server warehouse search respects server and account scopes");
        check(restarted.rememberContainer(OWNER_ALT, NETHER, FIRST, snapshot(FIRST, null, "minecraft:netherrack", "下界岩", 4)), "observe another chest");
        check(!restarted.canRegisterWarehouse(OWNER_ALT, NETHER, "north vault")
                && !restarted.rememberWarehouse(OWNER_ALT, NETHER, "north vault", FIRST, null), "new aliases must be unique across dimensions");
        check(restarted.canRegisterWarehouse(OWNER_ALT, OTHER_SERVER, "north vault"), "another server may reuse the alias");
        check(restarted.rememberWarehouse(OWNER_ALT, NETHER, "Nether Vault", FIRST, null), "register a distinct alias");
        // Older documents omit the home status and could contain duplicate aliases across dimensions.
        var legacy = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        legacy.getAsJsonArray("warehouses").get(1).getAsJsonObject().getAsJsonObject("value").addProperty("alias", "North Vault");
        for (var row : legacy.getAsJsonArray("homes")) {
            row.getAsJsonObject().getAsJsonObject("value").remove("awaitingReturnVerification");
        }
        Files.writeString(file, legacy.toString(), StandardCharsets.UTF_8);
        restarted = new AiMemory(file);
        check(!restarted.isReadOnly() && restarted.warehouse(OWNER_ALT, NETHER, "North Vault").isEmpty()
                && restarted.hasWarehouseAlias(OWNER_ALT, NETHER, "North Vault"), "legacy ambiguous alias stays visible but cannot resolve");
        check(!restarted.home(OWNER_ALT, OVERWORLD, "wh_north").orElseThrow().awaitingReturnVerification(),
                "legacy homes without a status retain their confirmed label");
        check(restarted.rememberContainer(OWNER_ALT, OVERWORLD, FIRST, snapshot(FIRST, null, "minecraft:cobblestone", "圆石", 1)),
                "confirmed changed pairing replaces stale snapshot");
        check(restarted.warehouse(OWNER_ALT, OVERWORLD, "North Vault").orElseThrow().scope().equals(NETHER), "former warehouse is invalidated when its chest pairing changes");

        for (int i = 0; i < 126; i++) {
            check(restarted.rememberHome(OWNER_ALT, OVERWORLD, "wh_extra_" + i, STAND), "fill remaining home records");
        }
        check(!restarted.canRegisterWarehouse(OWNER_ALT, OVERWORLD, "East Vault"), "full home capacity blocks registration");

        AiMemory fullWarehouses = new AiMemory(file.resolveSibling("warehouse-cap.json"));
        check(fullWarehouses.rememberContainer(OWNER_ALT, OVERWORLD, FIRST, snapshot(FIRST, null, "minecraft:cobblestone", "圆石", 1)),
                "observe container for alias cap test");
        for (int i = 0; i < 128; i++) {
            check(fullWarehouses.rememberWarehouse(OWNER_ALT, OVERWORLD, "Alias " + i, FIRST, null), "fill warehouse records");
        }
        check(fullWarehouses.serverWarehouses(OWNER_ALT, NETHER, "Alias", 100).size() == 16,
                "server warehouse search clamps the requested limit");
        check(!fullWarehouses.canRegisterWarehouse(OWNER_ALT, OVERWORLD, "East Vault")
                && !fullWarehouses.rememberWarehouse(OWNER_ALT, OVERWORLD, "East Vault", FIRST, null),
                "full warehouse capacity blocks preflight and direct writes");
    }

    private static void warehouseRegistrationAfterSend(Path file) throws IOException {
        AiMemory memory = new AiMemory(file);
        String alias = "Quiet Vault", homeName = "jj_quiet";
        check(!memory.registerWarehouseAfterSetHomeSend(OWNER_ALT, OVERWORLD, alias, SECOND, homeName, STAND),
                "registration still requires a confirmed container snapshot");
        check(memory.rememberContainer(OWNER_ALT, OVERWORLD, SECOND,
                snapshot(SECOND, FIRST, "minecraft:cobblestone", "圆石", 3)), "observe the warehouse chest");

        Path parent = file.getParent();
        Path backup = parent.resolveSibling("sent-warehouse-backup");
        Files.move(parent, backup);
        Files.writeString(parent, "occupied", StandardCharsets.UTF_8);
        check(!memory.registerWarehouseAfterSetHomeSend(OWNER_ALT, OVERWORLD, alias, SECOND, homeName, STAND),
                "a persistence failure is reported after the local send");
        check(memory.home(OWNER_ALT, OVERWORLD, homeName).isEmpty() && memory.warehouse(OWNER_ALT, OVERWORLD, alias).isEmpty(),
                "a failed save publishes neither home nor warehouse");
        Files.delete(parent);
        Files.move(backup, parent);
        AiMemory restarted = new AiMemory(file);
        check(restarted.diary(OWNER_ALT).homes().isEmpty() && restarted.diary(OWNER_ALT).warehouses().isEmpty(),
                "a failed save leaves no durable orphan home or alias");

        // Simulate a successful typed send. No plugin message or timer is needed to register.
        check(memory.registerWarehouseAfterSetHomeSend(OWNER_ALT, OVERWORLD, alias, SECOND, homeName, STAND),
                "local send is enough to save both records");
        check(memory.recordEvent(OWNER_ALT, OVERWORLD, "warehouse_register", AiMemory.Outcome.REGISTERED,
                FIRST, null, -1, -1, "已发送 /sethome，待实际返回验证。"), "local registration has its own journal outcome");
        restarted = new AiMemory(file);
        var warehouse = restarted.warehouse(OWNER_ALT, NETHER, alias).orElseThrow();
        var home = restarted.home(OWNER_ALT, warehouse.scope(), warehouse.homeName()).orElseThrow();
        check(warehouse.containerPosition().equals(FIRST) && home.position().equals(STAND) && home.awaitingReturnVerification(),
                "reload resolves the alias, canonical chest and intended stand without claiming server confirmation");
        check(restarted.events(OWNER_ALT, OVERWORLD, 1).getFirst().outcome() == AiMemory.Outcome.REGISTERED,
                "the journal distinguishes local registration from confirmation after reload");
        check(!restarted.canRegisterWarehouse(OWNER_ALT, NETHER, "East Vault", "JJ_QUIET"),
                "registration cannot reuse a home name on this server across dimensions");
        check(!restarted.registerWarehouseAfterSetHomeSend(OWNER_ALT, OVERWORLD, alias, FIRST, "jj_unused", STAND)
                && restarted.home(OWNER_ALT, OVERWORLD, "jj_unused").isEmpty(), "duplicate alias cannot leave another home behind");
        check(!restarted.markHomeReturnVerified(OTHER_ALT, OVERWORLD, homeName)
                && !restarted.markHomeReturnVerified(OWNER_ALT, NETHER, homeName), "verification respects account and dimension scopes");

        // The teleport regression supplies the matching landing evidence before this caller-side update.
        check(restarted.markHomeReturnVerified(OWNER_ALT, OVERWORLD, homeName), "matching return can update the saved status");
        var verified = new AiMemory(file).home(OWNER_ALT, OVERWORLD, homeName).orElseThrow();
        check(!verified.awaitingReturnVerification() && verified.position().equals(STAND) && verified.time() == home.time(),
                "verification survives reload and retains the intended location and registration time");
    }

    private static void journal(Path file) {
        AiMemory memory = new AiMemory(file);
        for (int i = 0; i < 260; i++) {
            check(memory.recordEvent(OWNER_ALT, OVERWORLD, "container_withdraw", AiMemory.Outcome.PARTIAL,
                    FIRST, "minecraft:cobblestone", 3, 2, "缺货：" + i), "write structured partial result");
        }
        check(memory.recordEvent(OWNER_ALT, NETHER, "tpa", AiMemory.Outcome.UNKNOWN,
                null, null, -1, -1, "未确认传送落点"), "write unconfirmed result without inventing counts or location");
        check(!memory.recordEvent(OWNER_ALT, NETHER, "tpa", AiMemory.Outcome.FAILED,
                null, null, -1, -1, "password: demo-value"), "reject event with secret-like detail");
        AiMemory restarted = new AiMemory(file);
        var recent = restarted.events(OWNER_ALT, OVERWORLD, 1000);
        check(recent.size() == 16 && recent.getFirst().detail().equals("缺货：259"), "retrieval is bounded and newest-first");
        check(recent.getFirst().outcome() == AiMemory.Outcome.PARTIAL && recent.getFirst().requested() == 3 && recent.getFirst().actual() == 2,
                "partial result retains requested and confirmed quantities");
        var full = restarted.diary(OWNER_ALT).events();
        check(full.size() == 256 && full.getLast().detail().equals("缺货：5"), "journal retains at most 256 latest rows across scopes");
        var unknown = restarted.events(OWNER_ALT, NETHER, 2).getFirst();
        check(unknown.outcome() == AiMemory.Outcome.UNKNOWN && unknown.position() == null && unknown.actual() == -1, "unconfirmed stays unknown after reload");
        check(restarted.diary(OTHER_OWNER).events().isEmpty(), "journal is owner scoped");
    }

    private static void malformedDocuments(Path directory) throws IOException {
        List<String> documents = List.of("{\"version\":1,", "{\"version\":1}",
                "{\"version\":99,\"teachings\":[],\"containers\":[],\"homes\":[],\"warehouses\":[],\"events\":[]}",
                "{version:1,teachings:[],containers:[],homes:[],warehouses:[],events:[]}");
        for (int i = 0; i < documents.size(); i++) {
            Path file = directory.resolve("bad-" + i + ".json");
            String original = documents.get(i);
            Files.writeString(file, original, StandardCharsets.UTF_8);
            AiMemory memory = new AiMemory(file);
            check(memory.isReadOnly() && memory.diary(OWNER_ALT).readOnly(), "broken or unknown file disables writes");
            check(!memory.canRegisterWarehouse(OWNER_ALT, OVERWORLD, "North Vault"), "read-only state blocks registration preflight");
            check(memory.teach(OWNER_ALT, "仓库在北边").isEmpty() && !memory.removeTeaching(OWNER_ALT, "fake-id"), "mutations fail closed");
            check(Files.readString(file, StandardCharsets.UTF_8).equals(original), "original broken bytes are retained");
        }
    }

    private static void failedWrite(Path parent) throws IOException {
        Path file = parent.resolve("memory.json");
        AiMemory memory = new AiMemory(file);
        Files.writeString(parent, "occupied", StandardCharsets.UTF_8);
        check(memory.teach(OWNER_ALT, "先收圆石").isEmpty() && memory.diary(OWNER_ALT).teachings().isEmpty(),
                "failed filesystem write does not publish a mutation");
        Files.delete(parent);
        check(memory.teach(OWNER_ALT, "先收圆石").isPresent(), "file writes can recover after an ordinary I/O failure");
    }

    private static JsonObject snapshot(AiMemory.Position primary, AiMemory.Position other, String id, String label, int count) {
        var snapshot = new JsonObject();
        snapshot.addProperty("方块", "minecraft:chest");
        snapshot.add("xyz", xyz(primary));
        if (other != null) snapshot.add("另一半", xyz(other));
        snapshot.addProperty("最后确认", OBSERVED.toString());
        var entry = new JsonObject();
        entry.addProperty("物品", id);
        entry.addProperty("名称", label);
        entry.addProperty("数量", count);
        var items = new JsonArray();
        items.add(entry);
        snapshot.add("内容", items);
        return snapshot;
    }

    private static JsonArray xyz(AiMemory.Position position) {
        var result = new JsonArray();
        result.add(position.x());
        result.add(position.y());
        result.add(position.z());
        return result;
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
