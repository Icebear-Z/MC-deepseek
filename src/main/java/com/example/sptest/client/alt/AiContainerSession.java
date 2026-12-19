package com.example.sptest.client.alt;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.class_10938;
import net.minecraft.class_1707;
import net.minecraft.class_1713;
import net.minecraft.class_1799;
import net.minecraft.class_2281;
import net.minecraft.class_2338;
import net.minecraft.class_2561;
import net.minecraft.class_2595;
import net.minecraft.class_2596;
import net.minecraft.class_2624;
import net.minecraft.class_2645;
import net.minecraft.class_2649;
import net.minecraft.class_2653;
import net.minecraft.class_2745;
import net.minecraft.class_2813;
import net.minecraft.class_2815;
import net.minecraft.class_3719;
import net.minecraft.class_3917;
import net.minecraft.class_3944;
import net.minecraft.class_638;
import net.minecraft.class_746;
import net.minecraft.class_7923;
import net.minecraft.class_9834;

/** Client-thread, server-fed storage menu for one background alt. No foreground screen or local click prediction. */
public final class AiContainerSession {
    public enum Result { WAITING, CONFIRMED, UNKNOWN }
    private static final int MEMORY_LIMIT = 32;
    private static final int OBSERVATION_LIMIT = 8;
    private static final int ITEM_LIMIT = 54;
    private static final long INTERACTION_QUIET_NANOS = 1_000_000_000L;

    public record Target(String block, class_2338 pos, class_2338 other, class_2561 title) {
        int slots() { return other == null ? 27 : 54; }
        class_3917<class_1707> menuType() { return other == null ? class_3917.field_17326 : class_3917.field_17327; }

        public static Target at(class_638 world, class_2338 pos) {
            if (!loaded(world, pos)) return null;
            var state = world.method_8320(pos);
            String id = class_7923.field_41175.method_10221(state.method_26204()).toString();
            if (id.equals("minecraft:barrel") && world.method_8321(pos) instanceof class_3719 barrel) {
                return new Target(id, pos, null, barrel.method_5476());
            }
            if (!(id.equals("minecraft:chest") || id.equals("minecraft:trapped_chest"))
                    || !(world.method_8321(pos) instanceof class_2595 chest)) return null;
            var type = state.method_11654(class_2281.field_10770);
            if (type == class_2745.field_12569) return new Target(id, pos, null, chest.method_5476());
            var other = class_2281.method_72581(pos, state);
            if (!loaded(world, other) || !(world.method_8321(other) instanceof class_2595 neighbor)) return null;
            var next = world.method_8320(other);
            if (state.method_26204() != next.method_26204() || next.method_11654(class_2281.field_10770) != type.method_11824()
                    || state.method_11654(class_2281.field_10768) != next.method_11654(class_2281.field_10768)
                    || !class_2281.method_72581(other, next).equals(pos)) return null;
            class_2624 first = type == class_2745.field_12571 ? chest : neighbor;
            class_2624 second = first == chest ? neighbor : chest;
            class_2561 title = first.method_5797();
            if (title == null) title = second.method_5797();
            return new Target(id, pos, other, title == null ? class_2561.method_43471("container.chestDouble") : title);
        }

        private static boolean loaded(class_638 world, class_2338 pos) {
            return world.method_2935().method_12126(pos.method_10263() >> 4, pos.method_10260() >> 4, false) != null;
        }
    }

    private record Location(class_2338 first, class_2338 second) {
        static Location of(Target target) {
            var a = target.pos();
            var b = target.other();
            return b == null || Long.compare(a.method_10063(), b.method_10063()) < 0 ? new Location(a, b) : new Location(b, a);
        }
        boolean contains(class_2338 pos) { return first.equals(pos) || pos.equals(second); }
    }

    private final AltSession session;
    private final LinkedHashMap<Location, JsonObject> memory = new LinkedHashMap<>();
    private class_638 memoryWorld;
    private int unownedId = -1;
    private int openSequence = -1;
    private int otherUseSequence = -1;
    private boolean retiredCursor;
    private long retiredAt;
    private long lastOtherInteraction = System.nanoTime() - INTERACTION_QUIET_NANOS;
    private Menu active;

    AiContainerSession(AltSession session) { this.session = session; }

    public final class Menu {
        private final class_638 world = session.getWorld();
        private final class_746 player = session.getPlayer();
        private final long teleport = session.aiTeleportSequence();
        private final Target target;
        private class_1707 handler;
        private boolean initialized;
        private boolean invalid;
        private ClickEvidence pending;
        private int clicked;

        private Menu(Target target) { this.target = target; }

        public boolean usable() {
            return active == this && !invalid && world == session.getWorld() && player == session.getPlayer()
                    && teleport == session.aiTeleportSequence() && target.equals(Target.at(world, target.pos()))
                    && player.method_56093(target.pos(), 0.0)
                    && player.field_7512 == (handler == null ? player.field_7498 : handler);
        }
        public boolean ready() { return openSequence < 0 && initialized && usable(); }
        public Target target() { return target; }
        public int storageSlots() { return target.slots(); }
        public int size() { return storageSlots() + 36; }
        public int inventorySlot(int slot) { return handler.method_7611(slot).method_34266(); }
        public class_1799 stack(int slot) { return handler.method_7611(slot).method_7677(); }
        public class_1799 cursor() { return handler.method_34255(); }
        public boolean cursorMayHoldItems() { return handler != null && (!cursor().method_7960() || pending != null && pending.result() != Result.CONFIRMED); }
        public int capacity(int slot, class_1799 item) {
            var dest = handler.method_7611(slot);
            var stack = dest.method_7677();
            if (!dest.method_7680(item) || !stack.method_7960() && !class_1799.method_31577(stack, item)) return 0;
            return Math.max(0, Math.min(dest.method_7676(item), item.method_7914()) - stack.method_7947());
        }

        public Result result() { return pending == null ? Result.UNKNOWN : pending.result(); }

        public void consumeClick() { pending = null; }

        public boolean click(int slot, boolean right, class_1799 afterSlot, class_1799 afterCursor) {
            if (!ready() || !session.canUseAiControls() || pending != null || slot < 0 || slot >= size()) return false;
            var before = stack(slot);
            var cursor = cursor();
            var conn = session.getConnection();
            if (conn == null || !conn.method_10758()) return false;
            // Report the OLD cursor and no new slot hashes: changed values must be sent back by the server.
            var cursorHash = class_10938.method_68853(cursor, session.getPlayHandler().method_68823());
            int revision = handler.method_37421();
            var packet = new class_2813(handler.field_7763, revision, (short)slot, (byte)(right ? 1 : 0),
                    class_1713.field_7790, Int2ObjectMaps.emptyMap(), cursorHash);
            clicked = slot;
            pending = new ClickEvidence(revision, before, afterSlot, cursor, afterCursor);
            conn.method_10743(packet);
            return true;
        }

        public JsonObject remember() {
            if (!ready() || pending != null || !cursor().method_7960()) throw new IllegalStateException("unconfirmed container state");
            syncMemoryWorld();
            Location location = Location.of(target);
            memory.keySet().removeIf(key -> !key.equals(location) && (key.contains(target.pos())
                    || target.other() != null && key.contains(target.other())));
            JsonObject entry = new JsonObject();
            entry.addProperty("方块", target.block());
            entry.add("xyz", xyz(target.pos()));
            if (target.other() != null) entry.add("另一半", xyz(target.other()));
            entry.addProperty("最后确认", Instant.now().toString());
            record Item(String id, String name) {}
            Map<Item, Integer> contents = new LinkedHashMap<>();
            for (int slot = 0; slot < storageSlots(); slot++) {
                var stack = stack(slot);
                if (!stack.method_7960()) {
                    String comps = com.example.sptest.client.ai.AiItemContents.components(stack);
                    var item = new Item(class_7923.field_41178.method_10221(stack.method_7909()).toString(),
                            comps == null ? displayName(stack) : displayName(stack) + " | " + comps);
                    contents.merge(item, stack.method_7947(), Integer::sum);
                    String inner = com.example.sptest.client.ai.AiItemContents.describe(stack);
                    if (inner != null && !inner.isBlank()) {
                        contents.merge(new Item(item.id() + "#内", inner), 1, Integer::sum);
                    }
                }
            }
            JsonArray items = new JsonArray();
            contents.forEach((item, count) -> {
                JsonObject line = new JsonObject();
                line.addProperty("物品", item.id());
                line.addProperty("名称", item.name());
                line.addProperty("数量", count);
                items.add(line);
            });
            entry.add("内容", items);
            memory.putLast(location, entry);
            if (memory.size() > MEMORY_LIMIT) memory.pollFirstEntry();
            return entry.deepCopy();
        }

        public void close() { finish(this, true); }
    }

    public Menu begin(Target target, net.minecraft.class_3965 hit) {
        var player = session.getPlayer();
        if (active != null || openSequence >= 0 || unownedId >= 0 || !session.canUseAiControls() || !session.isConnectionOpen()
                || AltBaritoneManager.isControlling(session) || player.method_7325() || player.field_7512 != player.field_7498
                || otherUseSequence >= 0 || System.nanoTime() - lastOtherInteraction < INTERACTION_QUIET_NANOS
                || !player.field_7498.method_34255().method_7960() || session.isAiSneaking()
                || AltSettings.isRightClick(session.getName()) || AltSettings.isLeftClick(session.getName())
                || !target.equals(Target.at(session.getWorld(), hit.method_17777()))) return null;
        Menu menu = new Menu(target);
        active = menu;
        try {
            openSequence = session.aiRequestBlockUse(hit);
            if (openSequence < 0) {
                active = null;
                return null;
            }
        } catch (RuntimeException failure) {
            active = null;
            throw failure;
        }
        return menu;
    }

    boolean isActive() { return active != null; }
    boolean blocksPlayerMenu() { return isActive() || openSequence >= 0 || unownedId >= 0; }

    void reset() {
        if (active != null) finish(active, false);
        unownedId = -1;
        openSequence = -1;
        otherUseSequence = -1;
        retiredCursor = false;
        lastOtherInteraction = System.nanoTime() - INTERACTION_QUIET_NANOS;
        memory.clear();
        memoryWorld = null;
    }

    void beforeForeground() {
        closeOwned();
        unownedId = -1;
    }

    private void closeOwned() {
        if (active != null) finish(active, true);
    }

    void beforeOtherInteraction() {
        closeOwned();
        lastOtherInteraction = System.nanoTime();
    }

    void trackOtherUse(class_2596<?> packet) {
        if (packet instanceof net.minecraft.class_2885 use) otherUseSequence = use.method_42080();
        if (packet instanceof net.minecraft.class_2886 use) otherUseSequence = use.method_42081();
    }

    boolean hasRetiredCursor() { return retiredCursor && System.nanoTime() - retiredAt < INTERACTION_QUIET_NANOS; }
    boolean discardRetiredCursor() { return retiredCursor || blocksPlayerMenu(); }
    void playerSnapshot() { retiredCursor = false; }

    void acknowledgeUse(int sequence) {
        if (sequence >= otherUseSequence) otherUseSequence = -1;
        if (openSequence < 0 || sequence < openSequence) return;
        openSequence = -1;
        if (active != null && !active.initialized) active.invalid = true;
    }

    boolean open(class_3944 packet) {
        Menu menu = active;
        // The packet has no position. Only bind a single immediate reply of the expected vanilla type/title.
        if (menu == null || openSequence < 0 || menu.handler != null || !menu.usable() || !session.canUseAiControls()
                || packet.method_17592() <= 0 || packet.method_17593() != menu.target.menuType()
                || !menu.target.title().equals(packet.method_17594()) || unownedId >= 0) return false;
        menu.handler = menu.target.menuType().method_17434(packet.method_17592(), menu.player.method_31548());
        menu.player.field_7512 = menu.handler;
        return true;
    }

    void unowned(int id) {
        if (active != null) finish(active, false);
        unownedId = id;
    }

    void closed(class_2645 packet) {
        int id = packet.method_36148();
        if (unownedId == id) unownedId = -1;
        if (active != null && active.handler != null && active.handler.field_7763 == id) finish(active, false);
    }

    private void finish(Menu menu, boolean sendClose) {
        if (active != menu) return;
        active = null;
        menu.invalid = true;
        if (menu.handler == null || menu.player.field_7512 != menu.handler) return;
        if (menu.cursorMayHoldItems()) {
            retiredCursor = true;
            retiredAt = System.nanoTime();
        }
        menu.player.field_7512 = menu.player.field_7498;
        if (sendClose && !session.isForeground() && menu.player == session.getPlayer() && menu.world == session.getWorld()) {
            if (menu.initialized && openSequence < 0) {
                session.sendPacket(new class_2815(menu.handler.field_7763));
            } else {
                unownedId = menu.handler.field_7763;
            }
        }
    }

    /** Own matching slot/full/cursor packets; leave unrelated and player-menu updates to AltSession. */
    boolean inventory(class_2596<?> packet) {
        Menu menu = active;
        if (menu == null || menu.handler == null || menu.player.field_7512 != menu.handler) return false;
        var handler = menu.handler;
        int id = handler.field_7763;
        if (packet instanceof class_2649 full && full.comp_3837() == id) {
            if (full.comp_3839().size() != menu.size() || (!menu.initialized && !full.comp_3840().method_7960())) {
                menu.invalid = true;
                return true;
            }
            if (menu.initialized && !newer(full.comp_3838(), handler.method_37421())) return true;
            handler.method_7610(full.comp_3838(), full.comp_3839(), full.comp_3840());
            menu.initialized = true;
            if (menu.pending != null) menu.pending.observeFull(full.comp_3838(), menu.stack(menu.clicked), menu.cursor());
            return true;
        }
        if (packet instanceof class_2653 slot && slot.method_11452() == id) {
            int i = slot.method_11450();
            if (i < 0 || i >= menu.size()) menu.invalid = true;
            else if (menu.initialized && newer(slot.method_37439(), handler.method_37421())) {
                handler.method_7619(i, slot.method_37439(), slot.method_11449());
                if (menu.pending != null && menu.clicked == i) menu.pending.observeSlot(slot.method_37439(), menu.stack(i));
            }
            return true;
        }
        if (packet instanceof class_9834 update) {
            handler.method_34254(update.comp_2890());
            if (menu.pending != null) menu.pending.observeCursor(menu.cursor());
            else if (!menu.cursor().method_7960()) menu.invalid = true;
            return true;
        }
        return false;
    }

    public JsonArray memory() {
        syncMemoryWorld();
        JsonArray list = new JsonArray();
        int remaining = ITEM_LIMIT;
        for (JsonObject value : memory.reversed().values()) {
            if (list.size() == OBSERVATION_LIMIT || remaining == 0) break;
            JsonObject copy = value.deepCopy();
            JsonArray items = copy.getAsJsonArray("内容");
            if (items.size() > remaining) {
                while (items.size() > remaining) items.remove(items.size() - 1);
                copy.addProperty("内容已截取", true);
            }
            remaining -= items.size();
            list.add(copy);
        }
        return list;
    }

    private void syncMemoryWorld() {
        if (memoryWorld != session.getWorld()) {
            memory.clear();
            memoryWorld = session.getWorld();
        }
    }

    public static String displayName(class_1799 stack) {
        String clean = stack.method_7964().getString().replaceAll("[\\p{Cntrl}§]", " ").strip();
        return clean.substring(0, clean.offsetByCodePoints(0, Math.min(80, clean.codePointCount(0, clean.length()))));
    }

    private static JsonArray xyz(class_2338 pos) {
        JsonArray xyz = new JsonArray();
        xyz.add(pos.method_10263());
        xyz.add(pos.method_10264());
        xyz.add(pos.method_10260());
        return xyz;
    }

    private static boolean newer(int revision, int previous) {
        int distance = (revision - previous) & 32767;
        return distance != 0 && distance < 16384;
    }

    static final class ClickEvidence {
        private final int revision;
        private final class_1799 beforeSlot, afterSlot, beforeCursor, afterCursor;
        private boolean slotOk, cursorOk, unknown;

        ClickEvidence(int revision, class_1799 beforeSlot, class_1799 afterSlot,
                      class_1799 beforeCursor, class_1799 afterCursor) {
            this.revision = revision;
            this.beforeSlot = beforeSlot.method_7972();
            this.afterSlot = afterSlot.method_7972();
            this.beforeCursor = beforeCursor.method_7972();
            this.afterCursor = afterCursor.method_7972();
        }

        void observeSlot(int revision, class_1799 stack) {
            if (!newer(revision, this.revision)) return;
            if (class_1799.method_7973(afterSlot, stack)) slotOk = true;
            else if (slotOk || !class_1799.method_7973(beforeSlot, stack)) unknown = true;
        }

        void observeCursor(class_1799 cursor) {
            // Cursor packets carry no sync ID; vanilla sends them after the changed slot.
            if (!slotOk) return;
            if (class_1799.method_7973(afterCursor, cursor)) cursorOk = true;
            else if (cursorOk || !class_1799.method_7973(beforeCursor, cursor)) unknown = true;
        }

        void observeFull(int revision, class_1799 stack, class_1799 cursor) {
            if (!newer(revision, this.revision)) return;
            if (class_1799.method_7973(afterSlot, stack) && class_1799.method_7973(afterCursor, cursor)) {
                slotOk = cursorOk = true;
            } else unknown = true;
        }

        Result result() { return unknown ? Result.UNKNOWN : slotOk && cursorOk ? Result.CONFIRMED : Result.WAITING; }
    }
}
