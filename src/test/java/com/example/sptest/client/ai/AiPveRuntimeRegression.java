package com.example.sptest.client.ai;

import com.example.sptest.client.alt.AltSession;
import com.google.gson.JsonParser;
import net.minecraft.class_155;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2966;
import net.minecraft.class_9285;
import net.minecraft.class_9334;

/** Offline checks for trusted action metadata and vanilla held-weapon cooldowns. */
public final class AiPveRuntimeRegression {
    public static void main(String[] args) throws ReflectiveOperationException {
        metadataIsLocalOnly();
        heldWeaponControlsInterval();
        System.out.println("AiPveRuntimeRegression passed");
    }

    private static void metadataIsLocalOnly() {
        var hunt = parse("{\"name\":\"hunt\",\"args\":{\"id\":7}}");
        check(hunt.integer("id") == 7 && hunt.huntTarget() == null && hunt.exploreOrigin() == null,
                "wire hunts have only a numeric ID");
        rejects("{\"name\":\"hunt\",\"args\":{\"id\":7,\"huntTarget\":7}}");
        rejects("{\"name\":\"hunt\",\"args\":{\"id\":7},\"huntTarget\":7}");
        rejects("{\"name\":\"hunt\",\"args\":{\"id\":7,\"exploreOrigin\":{}}}");
        rejects("{\"name\":\"goto\",\"args\":{\"x\":1,\"y\":64,\"z\":2,\"exploreOrigin\":{}}}");

        var origin = new AiAction.ExploreOrigin("minecraft:overworld", new AiMemory.Position(0, 64, 0));
        var go = parse("{\"name\":\"goto\",\"args\":{\"x\":1,\"y\":64,\"z\":2}}");
        var bounded = go.withExploreOrigin(origin);
        check(bounded.exploreOrigin() == origin && go.exploreOrigin() == null, "trusted origin only on bounded copy");
        check(bounded.toJson().equals(go.toJson()), "origin is not serialized");
        check(AiAction.parse(bounded.toJson()).exploreOrigin() == null, "round trip cannot retain authority");
    }

    private static void heldWeaponControlsInterval() throws ReflectiveOperationException {
        class_155.method_36208();
        class_2966.method_12851();
        var cooldown = AltSession.class.getDeclaredMethod("aiHuntCooldownTicks", class_9285.class, double.class);
        cooldown.setAccessible(true);
        int fist = (int) cooldown.invoke(null, class_9285.field_49326, 4.0);
        int sword = (int) cooldown.invoke(null, modifiers(class_1802.field_8371), 4.0);
        int axe = (int) cooldown.invoke(null, modifiers(class_1802.field_8475), 4.0);
        check(fist == 5 && sword == 13 && axe > sword, "held vanilla weapon, not a fixed twenty-tick interval");
        check((int) cooldown.invoke(null, class_9285.field_49326, 0.0) == Integer.MAX_VALUE,
                "zero attack speed does not allow a repeated hit");
    }

    private static class_9285 modifiers(class_1792 item) {
        return new class_1799(item).method_58695(class_9334.field_49636, class_9285.field_49326);
    }

    private static AiAction parse(String json) {
        return AiAction.parse(JsonParser.parseString(json).getAsJsonObject());
    }

    private static void rejects(String json) {
        try {
            parse(json);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Untrusted metadata parsed: " + json);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
