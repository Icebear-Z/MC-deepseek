package com.example.sptest.client.alt;

import com.example.sptest.client.alt.AiContainerSession.ClickEvidence;
import com.example.sptest.client.alt.AiContainerSession.Result;
import com.example.sptest.client.alt.AiContainerSession.Target;
import java.util.ArrayList;
import net.minecraft.class_10630;
import net.minecraft.class_155;
import net.minecraft.class_1661;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2338;
import net.minecraft.class_2561;
import net.minecraft.class_2966;
import net.minecraft.class_9334;

public final class AiContainerRegression {
    private static final int REVISION = 42;
    private static final int BEFORE_COUNT = 12;
    private static final int AFTER_COUNT = 6;

    private AiContainerRegression() {}

    public static void main(String[] args) {
        run();
        System.out.println("AI container regressions passed");
    }

    public static void run() {
        // Load vanilla item registries without starting the client.
        class_155.method_36208();
        class_2966.method_12851();

        splitUpdatesRequireBothStacks();
        staleRevisionsAreIgnored();
        revisionsWrap();
        splitUpdatesRejectNonExactStacks();
        fullUpdateRequiresBothExactStacks();
        newerUnchangedFullUpdateIsUnknown();
        conflictingSlotBeforeConsumptionIsUnknown();
        genericMenusMapPlayerInventory();
    }

    private static void genericMenusMapPlayerInventory() {
        var first = new class_2338(0, 64, 0);
        var singleTitle = class_2561.method_43471("container.chest");
        var doubleTitle = class_2561.method_43471("container.chestDouble");
        checkGenericMenuMapping(new Target("minecraft:chest", first, null, singleTitle), 3);
        checkGenericMenuMapping(new Target("minecraft:chest", first, new class_2338(1, 64, 0), doubleTitle), 6);
    }

    private static void checkGenericMenuMapping(Target target, int rows) {
        // Generic slots use the actual 36-slot player inventory, but do not need a player to apply snapshots.
        var inventory = new class_1661(null, new class_10630());
        var menu = target.menuType().method_17434(1, inventory);
        int storageSlots = rows * 9;
        int size = storageSlots + 36;
        String layout = "9x" + rows;
        if (target.slots() != storageSlots || menu.method_17388() != rows || menu.field_7761.size() != size) {
            throw new AssertionError(layout + " menu must have " + storageSlots + " storage slots and 36 player slots");
        }

        var snapshot = new ArrayList<class_1799>(size);
        for (int i = 0; i < storageSlots; i++) snapshot.add(iron(i + 1));
        for (int i = 0; i < 36; i++) snapshot.add(new class_1799(class_1802.field_8695, i + 1));
        menu.method_7610(REVISION, snapshot, class_1799.field_8037);

        for (int i = 0; i < storageSlots; i++) {
            var slot = menu.method_7611(i);
            if (slot.field_7871 != menu.method_7629() || slot.method_34266() != i
                    || !class_1799.method_7973(menu.method_7629().method_5438(i), snapshot.get(i))) {
                throw new AssertionError(layout + " menu slot " + i + " did not write to storage slot " + i);
            }
        }
        for (int i = 0; i < 36; i++) {
            int menuIndex = storageSlots + i;
            // The vanilla menu lists main inventory (9..35) before the hotbar (0..8).
            int inventoryIndex = (i + 9) % 36;
            var slot = menu.method_7611(menuIndex);
            if (slot.field_7871 != inventory || slot.method_34266() != inventoryIndex
                    || !class_1799.method_7973(inventory.method_5438(inventoryIndex), snapshot.get(menuIndex))) {
                throw new AssertionError(layout + " menu slot " + menuIndex
                        + " did not write to player inventory slot " + inventoryIndex);
            }
        }
    }

    private static void splitUpdatesRequireBothStacks() {
        var slotFirst = splitClick(REVISION);
        expect(Result.WAITING, slotFirst, "no server evidence yet");
        slotFirst.observeSlot(REVISION + 1, iron(AFTER_COUNT));
        expect(Result.WAITING, slotFirst, "exact slot alone cannot confirm");
        slotFirst.observeCursor(iron(AFTER_COUNT));
        expect(Result.CONFIRMED, slotFirst, "slot then cursor confirms");

        var cursorFirst = splitClick(REVISION);
        cursorFirst.observeCursor(iron(AFTER_COUNT));
        expect(Result.WAITING, cursorFirst, "exact cursor alone cannot confirm");
        cursorFirst.observeSlot(REVISION + 1, iron(AFTER_COUNT));
        expect(Result.WAITING, cursorFirst, "matching slot cannot reuse an earlier unscoped cursor update");
        cursorFirst.observeCursor(iron(AFTER_COUNT));
        expect(Result.CONFIRMED, cursorFirst, "a fresh matching cursor after the scoped slot confirms");
    }

    private static void staleRevisionsAreIgnored() {
        var evidence = splitClick(REVISION);
        evidence.observeSlot(REVISION - 1, iron(AFTER_COUNT));
        evidence.observeCursor(iron(AFTER_COUNT));
        expect(Result.WAITING, evidence, "old matching slot cannot authorize cursor evidence");
        evidence.observeSlot(REVISION - 1, iron(AFTER_COUNT - 1));
        expect(Result.WAITING, evidence, "old contradictory slot cannot invalidate");
        evidence.observeFull(REVISION - 1, iron(AFTER_COUNT), iron(AFTER_COUNT));
        expect(Result.WAITING, evidence, "old matching snapshot cannot confirm");
        evidence.observeFull(REVISION, iron(BEFORE_COUNT), class_1799.field_8037);
        expect(Result.WAITING, evidence, "same-revision snapshot cannot reject the click");
        evidence.observeSlot(REVISION + 1, iron(AFTER_COUNT));
        expect(Result.WAITING, evidence, "fresh slot still needs a fresh cursor after stale updates");
        evidence.observeCursor(iron(AFTER_COUNT));
        expect(Result.CONFIRMED, evidence, "fresh slot and cursor can confirm after stale updates");
    }

    private static void revisionsWrap() {
        var evidence = splitClick(32767);
        evidence.observeSlot(0, iron(AFTER_COUNT));
        expect(Result.WAITING, evidence, "wrapped slot still needs cursor evidence");
        evidence.observeCursor(iron(AFTER_COUNT));
        expect(Result.CONFIRMED, evidence, "revision zero is newer than 32767");

        var afterWrap = splitClick(0);
        afterWrap.observeFull(32767, iron(AFTER_COUNT), iron(AFTER_COUNT));
        expect(Result.WAITING, afterWrap, "32767 is stale for a click sent at revision zero");
        afterWrap.observeFull(1, iron(AFTER_COUNT), iron(AFTER_COUNT));
        expect(Result.CONFIRMED, afterWrap, "fresh snapshot confirms after the wrap");
    }

    private static void splitUpdatesRejectNonExactStacks() {
        var wrongCount = splitClick(REVISION);
        wrongCount.observeSlot(REVISION + 1, iron(AFTER_COUNT));
        wrongCount.observeCursor(iron(AFTER_COUNT - 1));
        expect(Result.UNKNOWN, wrongCount, "cursor count must match exactly");

        var wrongItem = splitClick(REVISION);
        wrongItem.observeCursor(iron(AFTER_COUNT));
        wrongItem.observeSlot(REVISION + 1, new class_1799(class_1802.field_8695, AFTER_COUNT)); // Gold ingot
        expect(Result.UNKNOWN, wrongItem, "slot item must match exactly");

        var wrongComponents = splitClick(REVISION);
        wrongComponents.observeCursor(iron(AFTER_COUNT));
        var renamed = iron(AFTER_COUNT);
        renamed.method_57379(class_9334.field_49631, class_2561.method_43470("Renamed ingot"));
        wrongComponents.observeSlot(REVISION + 1, renamed);
        expect(Result.UNKNOWN, wrongComponents, "slot components must match exactly");
    }

    private static void fullUpdateRequiresBothExactStacks() {
        var exact = splitClick(REVISION);
        exact.observeFull(REVISION + 1, iron(AFTER_COUNT), iron(AFTER_COUNT));
        expect(Result.CONFIRMED, exact, "one fresh snapshot can provide both stacks");

        var slotOnly = splitClick(REVISION);
        slotOnly.observeFull(REVISION + 1, iron(AFTER_COUNT), class_1799.field_8037);
        expect(Result.UNKNOWN, slotOnly, "snapshot with only the expected slot is not enough");

        var cursorOnly = splitClick(REVISION);
        cursorOnly.observeFull(REVISION + 1, iron(BEFORE_COUNT), iron(AFTER_COUNT));
        expect(Result.UNKNOWN, cursorOnly, "snapshot with only the expected cursor is not enough");
    }

    private static void newerUnchangedFullUpdateIsUnknown() {
        var evidence = splitClick(REVISION);
        evidence.observeFull(REVISION + 1, iron(BEFORE_COUNT), class_1799.field_8037);
        expect(Result.UNKNOWN, evidence, "fresh snapshot of the unchanged state rejects the click");
    }

    private static void conflictingSlotBeforeConsumptionIsUnknown() {
        var evidence = splitClick(REVISION);
        evidence.observeSlot(REVISION + 1, iron(AFTER_COUNT));
        evidence.observeCursor(iron(AFTER_COUNT));
        // A later update can contradict both matching observations before the caller checks the result.
        evidence.observeSlot(REVISION + 2, iron(BEFORE_COUNT));
        expect(Result.UNKNOWN, evidence, "newer slot reverting to its old value invalidates unconsumed evidence");
    }

    private static ClickEvidence splitClick(int revision) {
        return new ClickEvidence(revision, iron(BEFORE_COUNT), iron(AFTER_COUNT),
                class_1799.field_8037, iron(AFTER_COUNT));
    }

    private static class_1799 iron(int count) {
        return new class_1799(class_1802.field_8620, count);
    }

    private static void expect(Result expected, ClickEvidence evidence, String scenario) {
        Result actual = evidence.result();
        if (actual != expected) throw new AssertionError(scenario + ": expected " + expected + ", got " + actual);
    }
}
