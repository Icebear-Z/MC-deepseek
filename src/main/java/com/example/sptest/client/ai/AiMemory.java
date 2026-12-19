package com.example.sptest.client.ai;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.net.IDN;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Durable observations and local records. Callers must authenticate the owner and preserve what was verified. */
public final class AiMemory {
    private static final int VERSION = 1;
    private static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
    private static final int MAX_SNAPSHOT_BYTES = 24 * 1024;
    private static final int MAX_TEACHINGS = 128;
    private static final int MAX_CONTAINERS = 128;
    private static final int MAX_HOMES = 128;
    private static final int MAX_WAREHOUSES = 128;
    private static final int MAX_EVENTS = 256;
    private static final int MAX_RETRIEVAL = 16;
    private static final int DEFAULT_PORT = 25565;
    private static final Pattern ACCOUNT = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern DIMENSION = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern ALIAS = Pattern.compile("[\\p{L}\\p{N}_-]+(?: [\\p{L}\\p{N}_-]+)*");
    private static final Pattern HOME = Pattern.compile("[A-Za-z0-9_-]{1,32}");
    private static final Pattern OPERATION = Pattern.compile("[A-Za-z0-9_-]{1,48}");
    private static final Pattern SECRET = Pattern.compile(
            "(?iu)密码|口令|密钥|令牌|验证码|(?:[a-z][a-z0-9+.-]*://[^\\s/]+@)|"
                    + "(?:^|[^\\p{L}\\p{N}])(?:password|passphrase|passwd|pwd|api[ _-]*key|"
                    + "access[ _-]*token|refresh[ _-]*token|session[ _-]*token|client[ _-]*secret|"
                    + "secret[ _-]*key|private[ _-]*key|credential[s]?|bearer)\\b|"
                    + "/(?:l|login|register|reg|changepassword)(?=\\s|$)|"
                    + "(?:sk-|gh[pousr]_|github_pat_|AKIA)[A-Za-z0-9_-]{8,}|"
                    + "\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}(?:\\.[A-Za-z0-9_-]+)?");
    private static final Pattern UNSAFE_TEXT = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Cs}§]");
    private static final Pattern SEARCH_WORD = Pattern.compile("[\\p{IsHan}]+|[\\p{L}\\p{N}_:-]+");
    private static final Gson GSON = new GsonBuilder().setStrictness(Strictness.STRICT).disableHtmlEscaping().create();

    public record Identity(String owner, String alt) {
        public Identity {
            owner = account(owner);
            alt = account(alt);
        }
    }

    public record Scope(String server, String dimension) {
        public Scope {
            server = normalizeServer(server);
            dimension = folded(dimension);
            if (dimension.length() > 128 || !DIMENSION.matcher(dimension).matches()) {
                throw new IllegalArgumentException("Invalid memory dimension");
            }
        }

        public static Scope of(String host, int port, String dimension) {
            Objects.requireNonNull(host, "host");
            host = host.strip();
            if (host.indexOf(':') >= 0 && !host.startsWith("[")) host = "[" + host + "]";
            return new Scope(host + ":" + port, dimension);
        }
    }

    public record Position(int x, int y, int z) {
        // The same signed packed ordering used by AiContainerSession for double chests.
        private long packed() {
            return ((long) x & 0x3ffffffL) << 38 | ((long) z & 0x3ffffffL) << 12 | ((long) y & 0xfffL);
        }
    }

    public record Teaching(String id, String text, long time) {}
    public record Container(Scope scope, Position position, JsonObject snapshot, long time) {
        public Container {
            snapshot = snapshot.deepCopy();
        }

        @Override public JsonObject snapshot() { return snapshot.deepCopy(); }
    }
    // Older records omit the flag and retain their previously confirmed status.
    public record Home(Scope scope, String name, Position position, long time, boolean awaitingReturnVerification) {}
    public record Warehouse(Scope scope, String alias, Position containerPosition, String homeName, long time) {}
    public enum Outcome { CONFIRMED, REGISTERED, PARTIAL, UNKNOWN, FAILED }
    /** A count of -1 means unknown or not applicable. A null position means there is no verified location. */
    public record Event(Scope scope, String operation, Outcome outcome, Position position, String item,
                        int requested, int actual, String detail, long time) {}
    public record Diary(List<Teaching> teachings, List<Home> homes, List<Container> containers,
                        List<Warehouse> warehouses, List<Event> events, boolean readOnly) {}

    private record Owned<T>(Identity identity, T value) {}
    private record State(int version, List<Owned<Teaching>> teachings, List<Owned<Container>> containers,
                         List<Owned<Home>> homes, List<Owned<Warehouse>> warehouses, List<Owned<Event>> events) {
        State() { this(VERSION, new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>()); }
        State(State source) {
            this(VERSION, new ArrayList<>(source.teachings), new ArrayList<>(source.containers),
                    new ArrayList<>(source.homes), new ArrayList<>(source.warehouses), new ArrayList<>(source.events));
        }
    }

    private static final class Holder {
        static final AiMemory INSTANCE = new AiMemory(FabricLoader.getInstance().getConfigDir().resolve("sptest_ai_memory.json"));
    }

    public static AiMemory get() { return Holder.INSTANCE; }

    private final Path file;
    private final boolean readOnly;
    private State state = new State();

    /** Separate path for offline tests. A damaged/newer file is left intact and disables writes. */
    public AiMemory(Path file) {
        this.file = Objects.requireNonNull(file, "file").toAbsolutePath();
        boolean blocked = false;
        try (var input = Files.newInputStream(this.file)) {
            byte[] bytes = input.readNBytes(MAX_FILE_BYTES + 1);
            if (bytes.length > MAX_FILE_BYTES) throw new IOException("Memory file too large");
            String json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            State loaded = GSON.fromJson(json, State.class);
            validate(loaded);
            state = loaded;
        } catch (NoSuchFileException ignored) {
            // Start empty; opening the diary does not create a file.
        } catch (IOException | RuntimeException e) {
            blocked = true;
            System.err.println("[Sptest-AI] 无法读取日记；已保留原文件并停用写入");
        }
        readOnly = blocked;
    }

    public boolean isReadOnly() { return readOnly; }

    public static boolean safeTeachingText(String text) {
        return safeText(text, 256, false) && !SECRET.matcher(folded(text)).find() && !text.strip().startsWith("/");
    }

    public static boolean validAlias(String name) {
        if (!safeText(name, 32, false)) return false;
        String clean = aliasDisplay(name);
        return !SECRET.matcher(folded(clean)).find() && ALIAS.matcher(clean).matches();
    }

    public synchronized Optional<Teaching> teach(Identity identity, String text) {
        Objects.requireNonNull(identity, "identity");
        if (readOnly || !safeTeachingText(text)) return Optional.empty();
        String clean = text.strip();
        var previous = first(state.teachings, identity, entry -> folded(entry.text).equals(folded(clean)));
        if (previous.isPresent()) return previous;
        State next = new State(state);
        Teaching entry = new Teaching(UUID.randomUUID().toString(), clean, System.currentTimeMillis());
        next.teachings.add(new Owned<>(identity, entry));
        if (next.teachings.size() > MAX_TEACHINGS) next.teachings.removeFirst();
        return save(next) ? Optional.of(entry) : Optional.empty();
    }

    public synchronized boolean removeTeaching(Identity identity, String id) {
        Objects.requireNonNull(identity, "identity");
        if (readOnly || id == null) return false;
        State next = new State(state);
        return next.teachings.removeIf(row -> row.identity.equals(identity) && row.value.id.equals(id)) && save(next);
    }

    public synchronized List<Teaching> teachings(Identity identity, String query, int limit) {
        return retrieve(state.teachings, identity, entry -> true, Teaching::text, query, limit);
    }

    public synchronized boolean rememberContainer(Identity identity, Scope scope, Position position, JsonObject snapshot) {
        requireScope(identity, scope);
        if (readOnly || position == null || snapshot == null) return false;
        Position primary;
        Position other;
        long time;
        try {
            primary = checkedSnapshot(snapshot);
            other = snapshotOther(snapshot);
            if (!position.equals(primary) && !position.equals(other)) return false;
            time = Instant.parse(snapshot.get("最后确认").getAsString()).toEpochMilli();
            if (time <= 0) return false;
        } catch (RuntimeException e) {
            return false;
        }
        Position canonical = other != null && other.packed() < primary.packed() ? other : primary;
        Container updated = new Container(scope, canonical, snapshot, time);
        State next = new State(state);
        // A changed chest pairing invalidates aliases for the old target, even if the canonical half is unchanged.
        next.containers.removeIf(row -> {
            Container old = row.value;
            if (!row.identity.equals(identity) || !old.scope.equals(scope) || !overlaps(old, primary, other)) return false;
            if (!sameTarget(old, updated)) {
                next.warehouses.removeIf(alias -> alias.identity.equals(identity) && alias.value.scope.equals(scope)
                        && alias.value.containerPosition.equals(old.position));
            }
            return true;
        });
        next.containers.add(new Owned<>(identity, updated));
        if (next.containers.size() > MAX_CONTAINERS) {
            // Never evict the snapshot of a registered warehouse to make room for an ordinary observation.
            var oldest = next.containers.stream().filter(row -> row.value != updated && next.warehouses.stream().noneMatch(alias ->
                    alias.identity.equals(row.identity) && alias.value.scope.equals(row.value.scope)
                            && alias.value.containerPosition.equals(row.value.position))).findFirst();
            if (oldest.isEmpty()) return false;
            next.containers.remove(oldest.get());
        }
        return save(next);
    }

    public synchronized Optional<Container> container(Identity identity, Scope scope, Position position) {
        requireScope(identity, scope);
        return first(state.containers, identity, entry -> entry.scope.equals(scope) && overlaps(entry, position, null));
    }

    public synchronized List<Container> containers(Identity identity, Scope scope, String query, int limit) {
        requireScope(identity, scope);
        return retrieve(state.containers, identity, entry -> entry.scope.equals(scope),
                entry -> containerSearch(identity, entry), query, limit);
    }

    public synchronized List<Container> serverContainers(Identity identity, Scope scope, String query, int limit) {
        requireScope(identity, scope);
        return retrieve(state.containers, identity, entry -> entry.scope.server.equals(scope.server),
                entry -> containerSearch(identity, entry), query, limit);
    }

    public synchronized boolean rememberHome(Identity identity, Scope scope, String name, Position position) {
        requireScope(identity, scope);
        if (readOnly || position == null || !validHome(name)) return false;
        // /home resolves by server and name, not by the dimension the alt is standing in.
        var existing = serverHome(identity, scope, name);
        if (existing.isPresent()) return existing.get().scope.equals(scope) && existing.get().position.equals(position);
        if (state.homes.size() >= MAX_HOMES) return false;
        State next = new State(state);
        next.homes.add(new Owned<>(identity, new Home(scope, name, position, System.currentTimeMillis(), false)));
        return save(next);
    }

    public synchronized Optional<Home> home(Identity identity, Scope scope, String name) {
        requireScope(identity, scope);
        return first(state.homes, identity, entry -> entry.scope.equals(scope) && entry.name.equalsIgnoreCase(name));
    }

    public synchronized List<Home> homes(Identity identity, Scope scope, int limit) {
        requireScope(identity, scope);
        return retrieve(state.homes, identity, entry -> entry.scope.equals(scope), Home::name, null, limit);
    }

    /** Links existing records. An established alias or home binding cannot be silently reassigned. */
    public synchronized boolean rememberWarehouse(Identity identity, Scope scope, String alias, Position containerPosition, String homeName) {
        requireScope(identity, scope);
        if (readOnly || !validAlias(alias)) return false;
        var target = container(identity, scope, containerPosition);
        if (target.isEmpty()) return false;
        Home linked = homeName == null || homeName.isBlank() ? null : home(identity, scope, homeName).orElse(null);
        if (homeName != null && !homeName.isBlank() && linked == null) return false;
        String key = aliasKey(alias);
        var existing = first(state.warehouses, identity, entry -> entry.scope.equals(scope) && aliasKey(entry.alias).equals(key));
        String association = linked == null ? null : linked.name;
        Position canonical = target.get().position;
        if (existing.isPresent()) {
            Warehouse old = existing.get();
            if (!old.containerPosition.equals(canonical)) return false;
            if (association == null || Objects.equals(old.homeName, association)) return true;
            if (old.homeName != null) return false;
        } else if (state.warehouses.size() >= MAX_WAREHOUSES || hasWarehouseAlias(identity, scope, alias)) {
            return false;
        }
        State next = new State(state);
        existing.ifPresent(entry -> next.warehouses.remove(new Owned<>(identity, entry)));
        next.warehouses.add(new Owned<>(identity, new Warehouse(scope, existing.map(Warehouse::alias).orElseGet(() -> aliasDisplay(alias)),
                canonical, association, System.currentTimeMillis())));
        return save(next);
    }

    /** Looks in every dimension of this server, but never guesses if the alias is not unique. */
    /** 删除仓库登记：alias 为空表示删掉该维度全部。 */
    public synchronized int forgetWarehouses(Identity identity, Scope scope, String alias) {
        if (readOnly) return -1;
        State next = new State(state);
        int before = next.warehouses.size();
        String key = alias == null || alias.isBlank() ? null : aliasKey(alias);
        next.warehouses.removeIf(row -> row.identity.equals(identity) && row.value.scope.equals(scope)
                && (key == null || aliasKey(row.value.alias).equals(key)));
        int removed = before - next.warehouses.size();
        if (removed > 0) {
            save(next);
        }
        return removed;
    }
    public synchronized Optional<Warehouse> warehouse(Identity identity, Scope current, String alias) {
        requireScope(identity, current);
        if (!validAlias(alias)) return Optional.empty();
        String key = aliasKey(alias);
        Warehouse match = null;
        for (var row : state.warehouses) {
            if (!row.identity.equals(identity) || !row.value.scope.server.equals(current.server)
                    || !aliasKey(row.value.alias).equals(key)) continue;
            if (match != null) return Optional.empty();
            match = row.value;
        }
        return Optional.ofNullable(match);
    }

    /** Checks space for a new home and warehouse before a caller asks the server to set the home. */
    public synchronized boolean canRegisterWarehouse(Identity identity, Scope scope, String alias) {
        requireScope(identity, scope);
        return !readOnly && state.homes.size() < MAX_HOMES && state.warehouses.size() < MAX_WAREHOUSES
                && validAlias(alias) && !hasWarehouseAlias(identity, scope, alias);
    }

    synchronized boolean canRegisterWarehouse(Identity identity, Scope scope, String alias, String homeName) {
        return canRegisterWarehouse(identity, scope, alias) && validHome(homeName) && serverHome(identity, scope, homeName).isEmpty();
    }

    /** Commits the intended stand and the warehouse together after the local /sethome send returns. */
    synchronized boolean registerWarehouseAfterSetHomeSend(Identity identity, Scope scope, String alias, Position containerPosition,
                                                           String homeName, Position intendedStand) {
        if (intendedStand == null || !canRegisterWarehouse(identity, scope, alias, homeName)) return false;
        var target = container(identity, scope, containerPosition);
        if (target.isEmpty()) return false;
        long now = System.currentTimeMillis();
        State next = new State(state);
        next.homes.add(new Owned<>(identity, new Home(scope, homeName, intendedStand, now, true)));
        next.warehouses.add(new Owned<>(identity, new Warehouse(scope, aliasDisplay(alias), target.get().position, homeName, now)));
        return save(next);
    }

    /** Caller must have verified a matching /home landing on the current connection. */
    synchronized boolean markHomeReturnVerified(Identity identity, Scope scope, String name) {
        if (readOnly) return false;
        var saved = home(identity, scope, name).orElse(null);
        if (saved == null) return false;
        if (!saved.awaitingReturnVerification) return true;
        State next = new State(state);
        int index = next.homes.indexOf(new Owned<>(identity, saved));
        next.homes.set(index, new Owned<>(identity, new Home(saved.scope, saved.name, saved.position, saved.time, false)));
        return save(next);
    }

    private Optional<Home> serverHome(Identity identity, Scope scope, String name) {
        return first(state.homes, identity, entry -> entry.scope.server.equals(scope.server) && entry.name.equalsIgnoreCase(name));
    }

    /** An ambiguous alias is still taken on this server. */
    public synchronized boolean hasWarehouseAlias(Identity identity, Scope scope, String alias) {
        requireScope(identity, scope);
        if (!validAlias(alias)) return false;
        String key = aliasKey(alias);
        return first(state.warehouses, identity, entry -> entry.scope.server.equals(scope.server)
                && aliasKey(entry.alias).equals(key)).isPresent();
    }

    public synchronized List<Warehouse> warehouses(Identity identity, Scope scope, String query, int limit) {
        requireScope(identity, scope);
        return retrieve(state.warehouses, identity, entry -> entry.scope.equals(scope), Warehouse::alias, query, limit);
    }

    public synchronized List<Warehouse> serverWarehouses(Identity identity, Scope scope, String query, int limit) {
        requireScope(identity, scope);
        return retrieve(state.warehouses, identity, entry -> entry.scope.server.equals(scope.server), Warehouse::alias, query, limit);
    }

    public synchronized boolean recordEvent(Identity identity, Scope scope, String operation, Outcome outcome, Position position,
                                            String item, int requested, int actual, String detail) {
        requireScope(identity, scope);
        if (readOnly) return false;
        Event entry = new Event(scope, operation, outcome, position, item == null ? "" : item.strip(), requested, actual,
                detail == null ? "" : detail.strip(), System.currentTimeMillis());
        if (!validEvent(entry)) return false;
        State next = new State(state);
        next.events.add(new Owned<>(identity, entry));
        if (next.events.size() > MAX_EVENTS) next.events.removeFirst();
        return save(next);
    }

    public synchronized List<Event> events(Identity identity, Scope scope, int limit) {
        requireScope(identity, scope);
        return retrieve(state.events, identity, entry -> entry.scope.equals(scope), Event::operation, null, limit);
    }

    /** Local UI only. All lists remain bounded by the store caps and restricted to the supplied account pair. */
    public synchronized Diary diary(Identity identity) {
        Objects.requireNonNull(identity, "identity");
        return new Diary(newest(state.teachings, identity), newest(state.homes, identity), newest(state.containers, identity),
                newest(state.warehouses, identity), newest(state.events, identity), readOnly);
    }

    private boolean save(State next) {
        Path temporary = null;
        try {
            byte[] bytes = GSON.toJson(next).getBytes(StandardCharsets.UTF_8);
            if (bytes.length > MAX_FILE_BYTES) return false;
            Path directory = file.getParent();
            Files.createDirectories(directory);
            temporary = Files.createTempFile(directory, ".sptest-ai-memory-", ".tmp");
            Files.write(temporary, bytes);
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            state = next;
            return true;
        } catch (IOException | RuntimeException e) {
            System.err.println("[Sptest-AI] 无法保存日记；未更改已保存的记忆");
            return false;
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
            }
        }
    }

    private static void validate(State data) {
        if (data == null || data.version != VERSION) throw new IllegalArgumentException("Unsupported memory version");
        validateRows(data.teachings, MAX_TEACHINGS, entry -> entry.time > 0 && safeTeachingText(entry.text)
                && entry.id != null && UUID.fromString(entry.id).toString().equals(entry.id));
        validateRows(data.containers, MAX_CONTAINERS, entry -> {
            Position anchor = checkedSnapshot(entry.snapshot);
            Position other = snapshotOther(entry.snapshot);
            Position canonical = other != null && other.packed() < anchor.packed() ? other : anchor;
            long observed = Instant.parse(entry.snapshot.get("最后确认").getAsString()).toEpochMilli();
            return entry.scope != null && canonical.equals(entry.position) && observed > 0 && entry.time == observed;
        });
        validateRows(data.homes, MAX_HOMES, entry -> entry.scope != null && entry.time > 0 && validHome(entry.name) && entry.position != null);
        validateRows(data.warehouses, MAX_WAREHOUSES, entry -> entry.scope != null && entry.time > 0
                && validAlias(entry.alias) && entry.containerPosition != null && (entry.homeName == null || validHome(entry.homeName)));
        validateRows(data.events, MAX_EVENTS, AiMemory::validEvent);
        for (var row : data.warehouses) {
            var entry = row.value;
            if (first(data.containers, row.identity, c -> c.scope.equals(entry.scope) && c.position.equals(entry.containerPosition)).isEmpty()
                    || entry.homeName != null && first(data.homes, row.identity, h -> h.scope.equals(entry.scope) && h.name.equals(entry.homeName)).isEmpty()) {
                throw new IllegalArgumentException("Unresolved warehouse reference");
            }
        }
        if (!unique(data.teachings, Teaching::id)
                || !unique(data.containers, c -> List.of(c.scope, c.position))
                || !unique(data.homes, h -> List.of(h.scope.server, folded(h.name)))
                || !unique(data.warehouses, w -> List.of(w.scope, aliasKey(w.alias)))) {
            throw new IllegalArgumentException("Duplicate memory record");
        }
        record Part(Identity identity, Scope scope, Position position) {}
        var parts = new HashSet<Part>();
        for (var row : data.containers) {
            Position primary = coordinates(row.value.snapshot.get("xyz"));
            Position other = snapshotOther(row.value.snapshot);
            if (!parts.add(new Part(row.identity, row.value.scope, primary))
                    || other != null && !parts.add(new Part(row.identity, row.value.scope, other))) {
                throw new IllegalArgumentException("Overlapping container records");
            }
        }
    }

    private static <T> void validateRows(List<Owned<T>> rows, int cap, Predicate<T> valid) {
        if (rows == null || rows.size() > cap || rows.stream().anyMatch(row -> row == null || row.identity == null
                || row.value == null || !valid.test(row.value))) throw new IllegalArgumentException("Invalid memory record");
    }

    private static <T> boolean unique(List<Owned<T>> rows, Function<T, Object> key) {
        var seen = new HashSet<Owned<Object>>();
        return rows.stream().allMatch(row -> seen.add(new Owned<>(row.identity, key.apply(row.value))));
    }

    private static Position checkedSnapshot(JsonObject snapshot) {
        String block = string(snapshot.get("方块"));
        if (block == null || !DIMENSION.matcher(block).matches() || block.length() > 128) throw new IllegalArgumentException("Invalid container block");
        Position primary = coordinates(snapshot.get("xyz"));
        Position other = snapshotOther(snapshot);
        if (other != null && (primary.y != other.y || Math.abs((long)primary.x - other.x) + Math.abs((long)primary.z - other.z) != 1)) {
            throw new IllegalArgumentException("Invalid double-chest pair");
        }
        JsonElement contents = snapshot.get("内容");
        if (!(contents instanceof JsonArray items) || items.size() > 54) throw new IllegalArgumentException("Invalid snapshot contents");
        for (JsonElement value : items) {
            if (!(value instanceof JsonObject item)) throw new IllegalArgumentException("Invalid snapshot item");
            String id = string(item.get("物品"));
            if (id == null || id.length() > 128 || !DIMENSION.matcher(id).matches()
                    || !safeText(string(item.get("名称")), 80, true) || integer(item.get("数量")) <= 0) {
                throw new IllegalArgumentException("Invalid snapshot item");
            }
        }
        if (snapshot.toString().getBytes(StandardCharsets.UTF_8).length > MAX_SNAPSHOT_BYTES) {
            throw new IllegalArgumentException("Snapshot too large");
        }
        return primary;
    }

    private static String string(JsonElement element) {
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString() ? element.getAsString() : null;
    }

    private static int integer(JsonElement element) {
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Expected an integer");
        }
        return element.getAsBigDecimal().intValueExact();
    }

    private static Position coordinates(JsonElement value) {
        if (!(value instanceof JsonArray xyz) || xyz.size() != 3) throw new IllegalArgumentException("Invalid snapshot coordinates");
        return new Position(integer(xyz.get(0)), integer(xyz.get(1)), integer(xyz.get(2)));
    }

    private static Position snapshotOther(JsonObject snapshot) {
        return snapshot.has("另一半") ? coordinates(snapshot.get("另一半")) : null;
    }

    private static boolean overlaps(Container entry, Position first, Position second) {
        Position anchor = coordinates(entry.snapshot.get("xyz"));
        Position other = snapshotOther(entry.snapshot);
        return anchor.equals(first) || anchor.equals(second) || other != null && (other.equals(first) || other.equals(second));
    }

    private static boolean sameTarget(Container first, Container second) {
        if (!first.position.equals(second.position) || !first.snapshot.get("方块").equals(second.snapshot.get("方块"))) return false;
        Position a = coordinates(first.snapshot.get("xyz")), b = snapshotOther(first.snapshot);
        Position c = coordinates(second.snapshot.get("xyz")), d = snapshotOther(second.snapshot);
        return a.equals(c) && Objects.equals(b, d) || a.equals(d) && Objects.equals(b, c);
    }

    private String containerSearch(Identity identity, Container entry) {
        var text = new StringBuilder(entry.scope.dimension).append(' ').append(entry.snapshot.get("方块").getAsString());
        var xyz = coordinates(entry.snapshot.get("xyz"));
        text.append(' ').append(xyz.x).append(' ').append(xyz.y).append(' ').append(xyz.z);
        var other = snapshotOther(entry.snapshot);
        if (other != null) text.append(' ').append(other.x).append(' ').append(other.y).append(' ').append(other.z);
        for (var item : entry.snapshot.getAsJsonArray("内容")) {
            var line = item.getAsJsonObject();
            text.append(' ').append(line.get("物品").getAsString()).append(' ').append(line.get("名称").getAsString());
        }
        for (var row : state.warehouses) {
            if (row.identity.equals(identity) && row.value.scope.equals(entry.scope) && row.value.containerPosition.equals(entry.position)) {
                text.append(' ').append(row.value.alias);
            }
        }
        return text.toString();
    }

    private record Scored<T>(T entry, int score) {}

    private static <T> List<T> retrieve(List<Owned<T>> rows, Identity identity, Predicate<T> scope, Function<T, String> search,
                                        String query, int limit) {
        Objects.requireNonNull(identity, "identity");
        if (limit <= 0) return List.of();
        String needle = query == null ? "" : folded(query.substring(0, Math.min(query.length(), 256)));
        var words = searchWords(needle);
        var matches = new ArrayList<Scored<T>>();
        for (var row : rows.reversed()) {
            if (!row.identity.equals(identity) || !scope.test(row.value)) continue;
            int score = 0;
            if (!needle.isEmpty()) {
                String value = folded(search.apply(row.value));
                if (value.contains(needle)) score += 32;
                for (String word : words) if (value.contains(word)) score++;
                if (score == 0) continue;
            }
            matches.add(new Scored<>(row.value, score));
        }
        return matches.stream().sorted(Comparator.comparingInt(Scored<T>::score).reversed())
                .limit(Math.min(limit, MAX_RETRIEVAL)).map(Scored::entry).toList();
    }

    private static LinkedHashSet<String> searchWords(String needle) {
        var words = new LinkedHashSet<String>();
        var matcher = SEARCH_WORD.matcher(needle);
        while (matcher.find()) {
            String word = matcher.group();
            words.add(word);
            int[] chars = word.codePoints().toArray();
            if (chars.length <= 2 || Character.UnicodeScript.of(chars[0]) != Character.UnicodeScript.HAN) continue;
            for (int i = 0; i + 1 < chars.length; i++) words.add(new String(chars, i, 2));
        }
        return words;
    }

    private static <T> Optional<T> first(List<Owned<T>> rows, Identity identity, Predicate<T> accept) {
        return rows.stream().filter(row -> row.identity.equals(identity) && accept.test(row.value)).map(Owned::value).findFirst();
    }

    private static <T> List<T> newest(List<Owned<T>> rows, Identity identity) {
        return rows.reversed().stream().filter(row -> row.identity.equals(identity)).map(Owned::value).toList();
    }

    private static boolean validEvent(Event entry) {
        return entry.scope != null && entry.time > 0 && entry.operation != null && OPERATION.matcher(entry.operation).matches()
                && entry.outcome != null && entry.requested >= -1 && entry.actual >= -1 && safeText(entry.item, 128, true)
                && safeText(entry.detail, 256, true) && !SECRET.matcher(folded(entry.item + " " + entry.detail)).find();
    }

    private static void requireScope(Identity identity, Scope scope) {
        Objects.requireNonNull(identity, "identity");
        Objects.requireNonNull(scope, "scope");
    }

    private static boolean safeText(String value, int max, boolean allowEmpty) {
        return value != null && !UNSAFE_TEXT.matcher(value).find() && (allowEmpty || !value.isBlank())
                && value.codePointCount(0, value.length()) <= max;
    }

    private static boolean validHome(String value) {
        return value != null && HOME.matcher(value).matches() && !SECRET.matcher(value).find();
    }

    private static String account(String name) {
        if (name == null || !ACCOUNT.matcher(name.strip()).matches()) throw new IllegalArgumentException("Invalid memory account");
        return name.strip().toLowerCase(Locale.ROOT);
    }

    private static String folded(String text) {
        return Normalizer.normalize(Objects.requireNonNull(text, "text"), Normalizer.Form.NFKC).strip().toLowerCase(Locale.ROOT);
    }

    private static String aliasDisplay(String text) { return text.strip().replaceAll("(?U)\\s+", " "); }
    private static String aliasKey(String text) { return aliasDisplay(folded(text)); }

    private static String normalizeServer(String address) {
        String value = Objects.requireNonNull(address, "server").strip();
        if (value.isEmpty() || value.length() > 320) throw new IllegalArgumentException("Invalid memory server");
        String host = value;
        int port = DEFAULT_PORT;
        if (value.startsWith("[")) {
            int end = value.indexOf(']');
            if (end < 0) throw new IllegalArgumentException("Invalid IPv6 server");
            host = value.substring(1, end);
            if (end + 1 < value.length()) {
                if (value.charAt(end + 1) != ':') throw new IllegalArgumentException("Invalid server port");
                port = port(value.substring(end + 2));
            }
        } else {
            int colon = value.indexOf(':');
            if (colon >= 0 && colon == value.lastIndexOf(':')) {
                host = value.substring(0, colon);
                port = port(value.substring(colon + 1));
            }
        }
        if (host.indexOf(':') >= 0) {
            try {
                // Only numeric IPv6 literals reach getByName; this must never perform a DNS lookup.
                if (!host.matches("[0-9a-fA-F:.]+")) throw new IllegalArgumentException("Invalid IPv6 server");
                InetAddress parsed = InetAddress.getByName(host);
                host = parsed instanceof Inet6Address ? "[" + parsed.getHostAddress() + "]" : parsed.getHostAddress();
            } catch (IOException e) {
                throw new IllegalArgumentException("Invalid IPv6 server", e);
            }
        } else {
            if (value.startsWith("[")) throw new IllegalArgumentException("Invalid IPv6 server");
            host = IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);
            if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
            if (host.isEmpty() || host.length() > 253) throw new IllegalArgumentException("Invalid memory server");
        }
        return host + ":" + port;
    }

    private static int port(String value) {
        if (!value.matches("[0-9]{1,5}")) throw new IllegalArgumentException("Invalid server port");
        int port = Integer.parseInt(value);
        if (port <= 0 || port > 65535) throw new IllegalArgumentException("Invalid server port");
        return port;
    }
}
