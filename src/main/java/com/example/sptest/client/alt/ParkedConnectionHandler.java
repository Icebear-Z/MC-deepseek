/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabricmc.fabric.impl.networking.RegistrationPayload
 *  net.minecraft.class_10182
 *  net.minecraft.class_10185
 *  net.minecraft.class_10264
 *  net.minecraft.class_10387
 *  net.minecraft.class_11653
 *  net.minecraft.class_11751
 *  net.minecraft.class_11752
 *  net.minecraft.class_1267
 *  net.minecraft.class_1297
 *  net.minecraft.class_1297$class_5529
 *  net.minecraft.class_1299
 *  net.minecraft.class_1657
 *  net.minecraft.class_1937
 *  net.minecraft.class_2338
 *  net.minecraft.class_2535
 *  net.minecraft.class_2539
 *  net.minecraft.class_2547
 *  net.minecraft.class_2561
 *  net.minecraft.class_2596
 *  net.minecraft.class_2598
 *  net.minecraft.class_2602
 *  net.minecraft.class_2604
 *  net.minecraft.class_2616
 *  net.minecraft.class_2626
 *  net.minecraft.class_2629
 *  net.minecraft.class_2637
 *  net.minecraft.class_2649
 *  net.minecraft.class_2653
 *  net.minecraft.class_2658
 *  net.minecraft.class_2661
 *  net.minecraft.class_2663
 *  net.minecraft.class_2666
 *  net.minecraft.class_2670
 *  net.minecraft.class_2672
 *  net.minecraft.class_2673
 *  net.minecraft.class_2675
 *  net.minecraft.class_2676
 *  net.minecraft.class_2678
 *  net.minecraft.class_2680
 *  net.minecraft.class_2684
 *  net.minecraft.class_2703
 *  net.minecraft.class_2708
 *  net.minecraft.class_2716
 *  net.minecraft.class_2718
 *  net.minecraft.class_2724
 *  net.minecraft.class_2726
 *  net.minecraft.class_2736
 *  net.minecraft.class_2739
 *  net.minecraft.class_2743
 *  net.minecraft.class_2744
 *  net.minecraft.class_2748
 *  net.minecraft.class_2749
 *  net.minecraft.class_2751
 *  net.minecraft.class_2752
 *  net.minecraft.class_2757
 *  net.minecraft.class_2761
 *  net.minecraft.class_2765
 *  net.minecraft.class_2767
 *  net.minecraft.class_2770
 *  net.minecraft.class_2772
 *  net.minecraft.class_2781
 *  net.minecraft.class_2783
 *  net.minecraft.class_2790
 *  net.minecraft.class_2793
 *  net.minecraft.class_2818
 *  net.minecraft.class_2827
 *  net.minecraft.class_2828$class_2830
 *  net.minecraft.class_2874
 *  net.minecraft.class_299
 *  net.minecraft.class_310
 *  net.minecraft.class_3469
 *  net.minecraft.class_3730
 *  net.minecraft.class_4282
 *  net.minecraft.class_5321
 *  net.minecraft.class_5455
 *  net.minecraft.class_5455$class_6890
 *  net.minecraft.class_5568
 *  net.minecraft.class_5888
 *  net.minecraft.class_5894
 *  net.minecraft.class_5900
 *  net.minecraft.class_5903
 *  net.minecraft.class_5904
 *  net.minecraft.class_5905
 *  net.minecraft.class_5912
 *  net.minecraft.class_634
 *  net.minecraft.class_636
 *  net.minecraft.class_6373
 *  net.minecraft.class_6374
 *  net.minecraft.class_638
 *  net.minecraft.class_638$class_5271
 *  net.minecraft.class_640
 *  net.minecraft.class_6603
 *  net.minecraft.class_6860
 *  net.minecraft.class_6880
 *  net.minecraft.class_743
 *  net.minecraft.class_7439
 *  net.minecraft.class_745
 *  net.minecraft.class_746
 *  net.minecraft.class_7597
 *  net.minecraft.class_7699
 *  net.minecraft.class_7701
 *  net.minecraft.class_7828
 *  net.minecraft.class_7832
 *  net.minecraft.class_7965
 *  net.minecraft.class_7975
 *  net.minecraft.class_8042
 *  net.minecraft.class_8588
 *  net.minecraft.class_8589
 *  net.minecraft.class_8591
 *  net.minecraft.class_8675
 *  net.minecraft.class_8709
 *  net.minecraft.class_8732
 *  net.minecraft.class_8733
 *  net.minecraft.class_8734
 *  net.minecraft.class_8736
 *  net.minecraft.class_8738
 *  net.minecraft.class_8739
 *  net.minecraft.class_9006
 *  net.minecraft.class_9095
 *  net.minecraft.class_9127
 *  net.minecraft.class_9129
 *  net.minecraft.class_9157
 *  net.minecraft.class_9173
 *  net.minecraft.class_9220
 *  net.minecraft.class_9247
 *  net.minecraft.class_9250
 *  net.minecraft.class_9782
 *  net.minecraft.class_9812
 *  net.minecraft.class_9834
 *  net.minecraft.class_9835
 */
package com.example.sptest.client.alt;

import com.example.sptest.client.alt.BackgroundPlayerState;
import com.example.sptest.client.alt.BossBarState;
import com.example.sptest.client.alt.ClientConnectionListenerAccessor;
import com.example.sptest.client.alt.PlayPacketQueue;
import com.example.sptest.client.mixin.ClientPlayNetworkHandlerAccessor;
import com.example.sptest.client.mixin.ClientWorldMapAccessor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.class_10182;
import net.minecraft.class_10185;
import net.minecraft.class_10264;
import net.minecraft.class_10387;
import net.minecraft.class_11653;
import net.minecraft.class_11751;
import net.minecraft.class_11752;
import net.minecraft.class_1267;
import net.minecraft.class_1297;
import net.minecraft.class_1299;
import net.minecraft.class_1657;
import net.minecraft.class_1937;
import net.minecraft.class_2338;
import net.minecraft.class_2535;
import net.minecraft.class_2539;
import net.minecraft.class_2547;
import net.minecraft.class_2561;
import net.minecraft.class_2596;
import net.minecraft.class_2598;
import net.minecraft.class_2602;
import net.minecraft.class_2604;
import net.minecraft.class_2616;
import net.minecraft.class_2626;
import net.minecraft.class_2629;
import net.minecraft.class_2637;
import net.minecraft.class_2649;
import net.minecraft.class_2653;
import net.minecraft.class_2658;
import net.minecraft.class_2661;
import net.minecraft.class_2663;
import net.minecraft.class_2666;
import net.minecraft.class_2670;
import net.minecraft.class_2672;
import net.minecraft.class_2673;
import net.minecraft.class_2675;
import net.minecraft.class_2676;
import net.minecraft.class_2678;
import net.minecraft.class_2680;
import net.minecraft.class_2684;
import net.minecraft.class_2703;
import net.minecraft.class_2708;
import net.minecraft.class_2716;
import net.minecraft.class_2718;
import net.minecraft.class_2724;
import net.minecraft.class_2726;
import net.minecraft.class_2736;
import net.minecraft.class_2739;
import net.minecraft.class_2743;
import net.minecraft.class_2744;
import net.minecraft.class_2748;
import net.minecraft.class_2749;
import net.minecraft.class_2751;
import net.minecraft.class_2752;
import net.minecraft.class_2757;
import net.minecraft.class_2761;
import net.minecraft.class_2765;
import net.minecraft.class_2767;
import net.minecraft.class_2770;
import net.minecraft.class_2772;
import net.minecraft.class_2781;
import net.minecraft.class_2783;
import net.minecraft.class_2790;
import net.minecraft.class_2793;
import net.minecraft.class_2818;
import net.minecraft.class_2827;
import net.minecraft.class_2828;
import net.minecraft.class_2874;
import net.minecraft.class_299;
import net.minecraft.class_310;
import net.minecraft.class_3469;
import net.minecraft.class_3730;
import net.minecraft.class_4282;
import net.minecraft.class_5321;
import net.minecraft.class_5455;
import net.minecraft.class_5568;
import net.minecraft.class_5888;
import net.minecraft.class_5894;
import net.minecraft.class_5900;
import net.minecraft.class_5903;
import net.minecraft.class_5904;
import net.minecraft.class_5905;
import net.minecraft.class_5912;
import net.minecraft.class_634;
import net.minecraft.class_636;
import net.minecraft.class_6373;
import net.minecraft.class_6374;
import net.minecraft.class_638;
import net.minecraft.class_640;
import net.minecraft.class_6603;
import net.minecraft.class_6860;
import net.minecraft.class_6880;
import net.minecraft.class_743;
import net.minecraft.class_7439;
import net.minecraft.class_745;
import net.minecraft.class_746;
import net.minecraft.class_7597;
import net.minecraft.class_7699;
import net.minecraft.class_7701;
import net.minecraft.class_7828;
import net.minecraft.class_7832;
import net.minecraft.class_7965;
import net.minecraft.class_7975;
import net.minecraft.class_8042;
import net.minecraft.class_8588;
import net.minecraft.class_8589;
import net.minecraft.class_8591;
import net.minecraft.class_8675;
import net.minecraft.class_8709;
import net.minecraft.class_8732;
import net.minecraft.class_8733;
import net.minecraft.class_8734;
import net.minecraft.class_8736;
import net.minecraft.class_8738;
import net.minecraft.class_8739;
import net.minecraft.class_9006;
import net.minecraft.class_9095;
import net.minecraft.class_9127;
import net.minecraft.class_9129;
import net.minecraft.class_9157;
import net.minecraft.class_9173;
import net.minecraft.class_9220;
import net.minecraft.class_9247;
import net.minecraft.class_9250;
import net.minecraft.class_9782;
import net.minecraft.class_9812;
import net.minecraft.class_9834;
import net.minecraft.class_9835;

public final class ParkedConnectionHandler
implements InvocationHandler {
    private static final Class<?> METEOR_ACCESSOR = ParkedConnectionHandler.loadOptionalClass("meteordevelopment.meteorclient.mixin.ClientPlayNetworkHandlerAccessor");
    private static final Map<class_2535, ParkedConnectionHandler> PARKED = Collections.synchronizedMap(new WeakHashMap());
    private final class_2535 connection;
    private final PlayPacketQueue playPacketQueue;
    private class_634 playHandler;
    private class_638 world;
    private class_746 player;
    private class_636 interactionManager;
    private volatile class_5455.class_6890 registries;
    private class_9173 clientRegistries;
    private class_9247 dataPackManager;
    private volatile class_7699 enabledFeatures = class_7701.field_40183;
    private final class_2602 proxy;
    private final class_8732 configProxy;
    private volatile boolean configuring;
    private volatile boolean awaitingJoin;
    private volatile boolean closed;
    private volatile String failure;
    private final Set<String> warnedPacketTypes = new HashSet<String>();
    private final BossBarState bossBars = new BossBarState();
    private boolean awaitingPosition;

    private ParkedConnectionHandler(class_2535 connection, class_634 original, class_636 interactionManager) {
        Class[] classArray;
        this.connection = connection;
        this.playPacketQueue = new PlayPacketQueue(arg_0 -> ((class_310)class_310.method_1551()).execute(arg_0), failure -> this.reject(failure));
        this.playHandler = original;
        this.interactionManager = interactionManager;
        this.world = original.method_2890();
        this.player = class_310.method_1551().field_1724;
        this.registries = original.method_29091();
        if (METEOR_ACCESSOR != null) {
            Class[] classArray2 = new Class[2];
            classArray2[0] = class_2602.class;
            classArray = classArray2;
            classArray2[1] = METEOR_ACCESSOR;
        } else {
            Class[] classArray3 = new Class[1];
            classArray = classArray3;
            classArray3[0] = class_2602.class;
        }
        Class[] interfaces = classArray;
        this.proxy = (class_2602)Proxy.newProxyInstance(ParkedConnectionHandler.class.getClassLoader(), interfaces, (InvocationHandler)this);
        this.configProxy = (class_8732)Proxy.newProxyInstance(ParkedConnectionHandler.class.getClassLoader(), new Class[]{class_8732.class}, (InvocationHandler)this);
    }

    public static void attach(class_2535 connection, class_5455.class_6890 registries) {
        class_634 original = class_310.method_1551().method_1562();
        if (original == null || original.method_48296() != connection) {
            throw new IllegalStateException("\u65e0\u6cd5\u83b7\u53d6\u5927\u53f7\u539f\u7f51\u7edc\u5904\u7406\u5668");
        }
        ParkedConnectionHandler.park(connection, original, class_310.method_1551().field_1761);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void park(class_2535 connection, class_634 original, class_636 interactionManager) {
        if (original.method_48296() != connection || original.method_2890() == null || class_310.method_1551().field_1724 == null || class_310.method_1551().field_1724.method_73183() != original.method_2890()) {
            throw new IllegalArgumentException("\u8fde\u63a5\u4e0e\u539f\u4e16\u754c\u4e0d\u5339\u914d");
        }
        Map<class_2535, ParkedConnectionHandler> map = PARKED;
        synchronized (map) {
            if (PARKED.containsKey(connection)) {
                return;
            }
            ParkedConnectionHandler handler = new ParkedConnectionHandler(connection, original, interactionManager);
            handler.bossBars.captureFromHud();
            BossBarState.clearHud();
            ((ClientConnectionListenerAccessor)connection).sptest$setPacketListener((class_2547)handler.proxy);
            PARKED.put(connection, handler);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void unpark(class_2535 connection, class_634 original) {
        Map<class_2535, ParkedConnectionHandler> map = PARKED;
        synchronized (map) {
            ParkedConnectionHandler handler = PARKED.get(connection);
            if (handler == null || handler.playHandler != original || handler.failure != null || handler.closed || !connection.method_10758() || handler.world == null || handler.player == null || handler.playHandler.method_2890() != handler.world) {
                throw new IllegalStateException("\u540e\u53f0\u4e16\u754c\u4e0d\u5b8c\u6574\uff0c\u4e0d\u80fd\u65e0\u91cd\u767b\u56de\u5207: " + (handler == null ? "\u672a\u505c\u653e" : handler.failure));
            }
            ((ClientConnectionListenerAccessor)connection).sptest$setPacketListener((class_2547)original);
            handler.bossBars.applyToHud();
            handler.playPacketQueue.close();
            PARKED.remove(connection);
        }
    }

    public static void detach(class_2535 connection) {
        ParkedConnectionHandler handler = PARKED.remove(connection);
        if (handler != null) {
            handler.closed = true;
            handler.playPacketQueue.close();
        }
    }

    public static boolean isParked(class_2535 connection) {
        return PARKED.containsKey(connection);
    }

    public static boolean isReady(class_2535 connection) {
        ParkedConnectionHandler handler = PARKED.get(connection);
        return handler != null && handler.isReady();
    }

    public static String getFailure(class_2535 connection) {
        ParkedConnectionHandler handler = PARKED.get(connection);
        return handler == null ? "\u672a\u505c\u653e" : handler.failure;
    }

    public static class_638 getParkedWorld(class_2535 connection) {
        ParkedConnectionHandler handler = PARKED.get(connection);
        return handler == null ? null : handler.world;
    }

    public static class_746 getParkedPlayer(class_2535 connection) {
        ParkedConnectionHandler handler = PARKED.get(connection);
        return handler == null ? null : handler.player;
    }

    public static class_634 getParkedHandler(class_2535 connection) {
        ParkedConnectionHandler handler = PARKED.get(connection);
        return handler == null ? null : handler.playHandler;
    }

    public static class_636 getParkedInteractionManager(class_2535 connection) {
        ParkedConnectionHandler handler = PARKED.get(connection);
        return handler == null ? null : handler.interactionManager;
    }

    private synchronized boolean isReady() {
        return !this.configuring && !this.awaitingJoin && !this.awaitingPosition && this.failure == null && !this.closed && this.connection.method_10758() && this.playHandler != null && this.world != null && this.player != null && this.interactionManager != null && this.playHandler.method_2890() == this.world && this.player.method_73183() == this.world;
    }

    private synchronized void reject(Object packet) {
        if (this.failure != null) {
            return;
        }
        this.failure = "\u4e0d\u652f\u6301\u540e\u53f0\u5305 " + packet.getClass().getName();
        System.err.println("[Sptest-Alt] \u5927\u53f7\u65e0\u6cd5\u65e0\u91cd\u767b\u56de\u5207: " + this.failure);
    }

    private synchronized void ignoreUnhandled(Object packet) {
        String type = packet.getClass().getSimpleName();
        if (this.warnedPacketTypes.add(type)) {
            System.err.println("[Sptest-Alt] \u5927\u53f7\u540e\u53f0\u5ffd\u7565\u672a\u5904\u7406 play \u5305 " + type);
        }
    }

    private synchronized void noteApplyFailure(Object packet, Throwable t) {
        String type = packet.getClass().getSimpleName();
        if (this.warnedPacketTypes.add("apply:" + type)) {
            System.err.println("[Sptest-Alt] \u5927\u53f7\u540e\u53f0\u5305\u5e94\u7528\u5931\u8d25(\u5df2\u5ffd\u7565) " + type + ": " + String.valueOf(t));
        }
    }

    private void applyOnMain(Object packet, Runnable update) {
        this.playPacketQueue.play(() -> {
            if (this.closed) {
                return;
            }
            try {
                update.run();
            }
            catch (Throwable t) {
                this.noteApplyFailure(packet, t);
            }
        });
    }

    private void removeEntitySafely(class_638 target, int entityId) {
        class_1297 entity = target.method_8469(entityId);
        if (entity == null || entity == this.player) {
            return;
        }
        entity.method_31745(class_1297.class_5529.field_26999);
        entity.method_36209();
    }

    private void addEntitySafely(class_638 target, class_1297 entity) {
        if (target == null || entity == null) {
            return;
        }
        this.removeEntitySafely(target, entity.method_5628());
        ((ClientWorldMapAccessor)target).sptest$getEntityManager().method_31870((class_1297)entity);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void applyBackgroundRespawn(class_2724 packet) {
        class_638 previousWorld = this.world;
        class_746 previousPlayer = this.player;
        class_8589 spawn = packet.comp_1728();
        class_638 nextWorld = previousWorld;
        if (spawn.comp_1554() != previousWorld.method_27983()) {
            class_638.class_5271 previous = previousWorld.method_28104();
            class_638.class_5271 properties = new class_638.class_5271(previous.method_207(), previous.method_152(), spawn.comp_1559());
            nextWorld = this.createBackgroundWorld(this.playHandler, properties, (class_5321<class_1937>)spawn.comp_1554(), (class_6880<class_2874>)spawn.comp_1553(), ((ClientPlayNetworkHandlerAccessor)this.playHandler).sptest$getChunkLoadDistance(), ((ClientPlayNetworkHandlerAccessor)this.playHandler).sptest$getSimulationDistance(), spawn.comp_1558(), spawn.comp_1555(), spawn.comp_2893());
            ((ClientWorldMapAccessor)nextWorld).sptest$putMapStates(((ClientWorldMapAccessor)previousWorld).sptest$getMapStates());
            ((ClientPlayNetworkHandlerAccessor)this.playHandler).setWorldField(nextWorld);
            ((ClientPlayNetworkHandlerAccessor)this.playHandler).sptest$setWorldProperties(properties);
        }
        class_746 nextPlayer = new class_746(class_310.method_1551(), nextWorld, this.playHandler, previousPlayer.method_3143(), previousPlayer.method_3130(), packet.method_48016((byte)2) ? previousPlayer.method_71091() : class_10185.field_54098, packet.method_48016((byte)2) && previousPlayer.method_5624());
        nextPlayer.field_3913 = new class_743(class_310.method_1551().field_1690);
        nextPlayer.method_5838(previousPlayer.method_5628());
        if (packet.method_48016((byte)2)) {
            List entries = previousPlayer.method_5841().method_46357();
            if (entries != null) {
                nextPlayer.method_5841().method_12779(entries);
            }
            nextPlayer.method_18799(previousPlayer.method_18798());
            nextPlayer.method_36456(previousPlayer.method_36454());
            nextPlayer.method_36457(previousPlayer.method_36455());
        } else {
            nextPlayer.method_33689();
            nextPlayer.method_36456(-180.0f);
        }
        if (packet.method_48016((byte)1)) {
            nextPlayer.method_6127().method_26846(previousPlayer.method_6127());
        } else {
            nextPlayer.method_6127().method_60614(previousPlayer.method_6127());
        }
        this.addEntitySafely(nextWorld, (class_1297)nextPlayer);
        BackgroundPlayerState.setGameModes(this.interactionManager, spawn.comp_1556(), spawn.comp_1557(), nextPlayer);
        nextPlayer.method_7268(previousPlayer.method_7302());
        nextPlayer.method_22420(previousPlayer.method_22419());
        nextPlayer.method_43120(spawn.comp_1560());
        nextPlayer.method_51850(spawn.comp_1561());
        nextPlayer.field_44911 = previousPlayer.field_44911;
        nextPlayer.field_44912 = previousPlayer.field_44912;
        this.world = nextWorld;
        this.player = nextPlayer;
        ParkedConnectionHandler parkedConnectionHandler = this;
        synchronized (parkedConnectionHandler) {
            this.awaitingPosition = true;
        }
        this.connection.method_10743((class_2596)new class_10387());
    }

    private void handleReconfiguration() {
        this.configuring = true;
        this.awaitingJoin = false;
        this.playPacketQueue.barrier(() -> {
            this.awaitingPosition = true;
        });
        this.clientRegistries = new class_9173();
        this.dataPackManager = null;
        this.connection.method_56330((class_9127)class_9157.field_48699, this.configProxy);
        this.connection.method_10743((class_2596)class_8591.field_48186);
        this.connection.method_56329(class_9157.field_48698);
    }

    private void handleConfigReady() {
        if (this.dataPackManager == null) {
            this.registries = this.clientRegistries.method_56585(class_5912.field_49043, this.registries, this.connection.method_10756());
        } else {
            try (class_6860 resources = this.dataPackManager.method_57046();){
                this.registries = this.clientRegistries.method_56585((class_5912)resources, this.registries, this.connection.method_10756());
            }
        }
        class_9127 inbound = class_9095.field_48173.method_68874(class_9129.method_56350((class_5455)this.registries));
        this.connection.method_56330(inbound, (class_2547)this.proxy);
        this.connection.method_10743((class_2596)class_8736.field_48700);
        class_9127 outbound = class_9095.field_48172.method_68875(class_9129.method_56350((class_5455)this.registries), () -> this.player != null && this.player.method_31549().field_7477);
        this.connection.method_56329(outbound);
        this.awaitingJoin = true;
        this.playPacketQueue.barrier(() -> {
            this.configuring = false;
        });
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void initWorld(class_2678 packet, class_5455.class_6890 joinRegistries, class_7699 joinFeatures) {
        class_310 client = class_310.method_1551();
        class_634 previous = this.playHandler;
        class_8675 state = new class_8675(new class_11653(), this.player.method_7334(), new class_7975(class_7965.field_41434, false, null, null), joinRegistries, joinFeatures, null, previous.method_45734(), null, Map.of(), null, Map.of(), class_9782.field_51977, Map.of(), false);
        class_634 handler = new class_634(client, this.connection, state);
        class_8589 spawn = packet.comp_1727();
        class_638.class_5271 properties = new class_638.class_5271(class_1267.field_5802, packet.comp_89(), spawn.comp_1559());
        class_638 nextWorld = this.createBackgroundWorld(handler, properties, (class_5321<class_1937>)spawn.comp_1554(), (class_6880<class_2874>)spawn.comp_1553(), packet.comp_98(), packet.comp_169(), spawn.comp_1558(), spawn.comp_1555(), spawn.comp_2893());
        ClientPlayNetworkHandlerAccessor accessor = (ClientPlayNetworkHandlerAccessor)handler;
        accessor.sptest$setChunkLoadDistance(packet.comp_98());
        accessor.sptest$setSimulationDistance(packet.comp_169());
        accessor.setWorldField(nextWorld);
        accessor.sptest$setWorldProperties(properties);
        accessor.sptest$setLoaded(true);
        class_636 manager = new class_636(client, handler);
        class_746 nextPlayer = new class_746(client, nextWorld, handler, new class_3469(), new class_299(), class_10185.field_54098, false);
        nextPlayer.field_3913 = new class_743(client.field_1690);
        nextPlayer.method_5838(packet.comp_88());
        this.addEntitySafely(nextWorld, (class_1297)nextPlayer);
        nextPlayer.method_7268(packet.comp_99());
        nextPlayer.method_22420(packet.comp_100());
        nextPlayer.method_53848(packet.comp_1964());
        nextPlayer.method_43120(spawn.comp_1560());
        nextPlayer.method_51850(spawn.comp_1561());
        BackgroundPlayerState.setGameModes(manager, spawn.comp_1556(), spawn.comp_1557(), nextPlayer);
        this.playHandler = handler;
        this.interactionManager = manager;
        this.world = nextWorld;
        this.player = nextPlayer;
        ParkedConnectionHandler parkedConnectionHandler = this;
        synchronized (parkedConnectionHandler) {
            this.awaitingJoin = false;
            this.awaitingPosition = true;
        }
        this.connection.method_10743((class_2596)new class_10387());
    }

    private class_638 createBackgroundWorld(class_634 handler, class_638.class_5271 properties, class_5321<class_1937> dimension, class_6880<class_2874> dimensionType, int viewDistance, int simulationDistance, boolean debug, long seed, int seaLevel) {
        return new class_638(handler, properties, dimension, dimensionType, viewDistance, simulationDistance, class_310.method_1551().field_1769, debug, seed, seaLevel){

            public void method_8413(class_2338 pos, class_2680 oldState, class_2680 newState, int flags) {
                if (!ParkedConnectionHandler.isParked(ParkedConnectionHandler.this.connection)) {
                    super.method_8413(pos, oldState, newState, flags);
                }
            }

            public void method_16109(class_2338 pos, class_2680 oldState, class_2680 newState) {
                if (!ParkedConnectionHandler.isParked(ParkedConnectionHandler.this.connection)) {
                    super.method_16109(pos, oldState, newState);
                }
            }

            public void method_18113(int x, int y, int z) {
                if (!ParkedConnectionHandler.isParked(ParkedConnectionHandler.this.connection)) {
                    super.method_18113(x, y, z);
                }
            }

            public void method_62146(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
                if (!ParkedConnectionHandler.isParked(ParkedConnectionHandler.this.connection)) {
                    super.method_62146(minX, minY, minZ, maxX, maxY, maxZ);
                }
            }

            public void method_62895(long sectionPos) {
                if (!ParkedConnectionHandler.isParked(ParkedConnectionHandler.this.connection)) {
                    super.method_62895(sectionPos);
                }
            }
        };
    }

    private static Class<?> loadOptionalClass(String className) {
        try {
            return Class.forName(className, false, ParkedConnectionHandler.class.getClassLoader());
        }
        catch (Throwable t) {
            return null;
        }
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) {
        Class<?> returnType;
        String name = method.getName();
        if ("toString".equals(name)) {
            return "ParkedConnection";
        }
        if ("hashCode".equals(name)) {
            return System.identityHashCode(proxy);
        }
        if ("equals".equals(name)) {
            return proxy == (args == null ? null : args[0]);
        }
        if (proxy == this.proxy && METEOR_ACCESSOR != null) {
            switch (name) {
                case "meteor$getCombinedDynamicRegistries": {
                    return this.registries;
                }
                case "meteor$getEnabledFeatures": {
                    return this.enabledFeatures;
                }
                case "meteor$getChunkLoadDistance": {
                    return 2;
                }
                case "meteor$getMessagePacker": 
                case "meteor$getLastSeenMessagesCollector": {
                    return null;
                }
            }
        }
        if ((returnType = method.getReturnType()) == Boolean.TYPE) {
            return method.getParameterCount() == 0 ? !this.closed && this.connection.method_10758() : true;
        }
        if (returnType == class_2598.class) {
            return class_2598.field_11942;
        }
        if (returnType == class_2539.class) {
            return proxy == this.configProxy ? class_2539.field_45671 : class_2539.field_20591;
        }
        if (returnType == class_9812.class) {
            return new class_9812((class_2561)class_2561.method_43470((String)"\u5927\u53f7\u4fdd\u6d3b\u8fde\u63a5\u5df2\u65ad\u5f00"));
        }
        if (args != null && args.length == 1 && args[0] != null) {
            Object arg = args[0];
            try {
                if (arg instanceof class_2670) {
                    class_2670 packet = (class_2670)arg;
                    this.connection.method_10743((class_2596)new class_2827(packet.method_11517()));
                } else if (arg instanceof class_6373) {
                    class_6373 packet = (class_6373)arg;
                    this.connection.method_10743((class_2596)new class_6374(packet.method_36950()));
                } else if (proxy == this.configProxy && arg instanceof class_8734) {
                    class_8734 packet = (class_8734)arg;
                    this.clientRegistries.method_56583(packet.comp_2258(), packet.comp_2259());
                } else if (proxy == this.configProxy && arg instanceof class_2790) {
                    class_2790 packet = (class_2790)arg;
                    this.clientRegistries.method_56586(packet.method_12000());
                } else if (proxy == this.configProxy && arg instanceof class_7832) {
                    class_7832 packet = (class_7832)arg;
                    this.enabledFeatures = class_7701.field_40180.method_45387((Iterable)packet.comp_1113());
                } else if (proxy == this.configProxy && arg instanceof class_9250) {
                    class_9250 packet = (class_9250)arg;
                    if (this.dataPackManager == null) {
                        this.dataPackManager = new class_9247();
                    }
                    this.connection.method_10743((class_2596)new class_9220(this.dataPackManager.method_57049(packet.comp_2356())));
                } else if (proxy == this.configProxy && arg instanceof class_11751) {
                    this.connection.method_10743((class_2596)class_11752.field_62060);
                } else if (proxy == this.configProxy && arg instanceof class_8733) {
                    this.handleConfigReady();
                } else if (proxy == this.configProxy) {
                    this.ignoreUnhandled(arg);
                } else if (arg instanceof class_2678) {
                    class_2678 packet = (class_2678)arg;
                    if (!this.awaitingJoin) {
                        this.ignoreUnhandled(arg);
                    } else {
                        this.awaitingJoin = false;
                        class_5455.class_6890 joinRegistries = this.registries;
                        class_7699 joinFeatures = this.enabledFeatures;
                        this.applyOnMain(arg, () -> this.initWorld(packet, joinRegistries, joinFeatures));
                    }
                } else if (arg instanceof class_2708) {
                    class_2708 packet = (class_2708)arg;
                    this.applyOnMain(arg, () -> {
                        class_746 parkedPlayer = this.player;
                        class_10182 next = class_10182.method_63639((class_10182)class_10182.method_63638((class_1297)parkedPlayer), (class_10182)packet.comp_3228(), (Set)packet.comp_3229());
                        parkedPlayer.method_33574(next.comp_3148());
                        parkedPlayer.method_18799(next.comp_3149());
                        parkedPlayer.method_36456(next.comp_3150());
                        parkedPlayer.method_36457(next.comp_3151());
                        this.connection.method_10743((class_2596)new class_2793(packet.comp_3133()));
                        this.connection.method_10743((class_2596)new class_2828.class_2830(parkedPlayer.method_23317(), parkedPlayer.method_23318(), parkedPlayer.method_23321(), parkedPlayer.method_36454(), parkedPlayer.method_36455(), false, false));
                        ParkedConnectionHandler parkedConnectionHandler = this;
                        synchronized (parkedConnectionHandler) {
                            this.awaitingPosition = false;
                        }
                    });
                } else if (arg instanceof class_2661 || arg instanceof class_9812) {
                    this.closed = true;
                    this.playPacketQueue.close();
                    this.reject(arg);
                } else if (arg instanceof class_2749) {
                    class_2749 packet = (class_2749)arg;
                    this.applyOnMain(arg, () -> {
                        this.player.method_3138(packet.method_11833());
                        this.player.method_7344().method_7580(packet.method_11831());
                        this.player.method_7344().method_7581(packet.method_11834());
                    });
                } else if (arg instanceof class_2748) {
                    class_2748 packet = (class_2748)arg;
                    this.applyOnMain(arg, () -> this.player.method_3145(packet.method_11830(), packet.method_11827(), packet.method_11828()));
                } else if (arg instanceof class_9835) {
                    class_9835 packet = (class_9835)arg;
                    this.applyOnMain(arg, () -> this.player.method_31548().method_5447(packet.comp_2891(), packet.comp_2892()));
                } else if (arg instanceof class_2649) {
                    class_2649 packet = (class_2649)arg;
                    this.applyOnMain(arg, () -> {
                        if (packet.comp_3837() == 0) {
                            this.player.field_7498.method_7610(packet.comp_3838(), packet.comp_3839(), packet.comp_3840());
                        } else if (packet.comp_3837() == this.player.field_7512.field_7763) {
                            this.player.field_7512.method_7610(packet.comp_3838(), packet.comp_3839(), packet.comp_3840());
                        } else {
                            this.ignoreUnhandled(arg);
                        }
                    });
                } else if (arg instanceof class_2653) {
                    class_2653 packet = (class_2653)arg;
                    this.applyOnMain(arg, () -> {
                        if (packet.method_11452() == 0) {
                            this.player.field_7498.method_7619(packet.method_11450(), packet.method_37439(), packet.method_11449());
                        } else if (packet.method_11452() == this.player.field_7512.field_7763) {
                            this.player.field_7512.method_7619(packet.method_11450(), packet.method_37439(), packet.method_11449());
                        } else {
                            this.ignoreUnhandled(arg);
                        }
                    });
                } else if (arg instanceof class_9834) {
                    class_9834 packet = (class_9834)arg;
                    this.applyOnMain(arg, () -> this.player.field_7512.method_34254(packet.comp_2890()));
                } else if (arg instanceof class_2604) {
                    class_2604 packet = (class_2604)arg;
                    this.applyOnMain(arg, () -> {
                        class_745 entity;
                        class_640 entry;
                        class_640 class_6402 = entry = packet.method_11169() == class_1299.field_6097 ? this.playHandler.method_2871(packet.method_11164()) : null;
                        class_745 class_7452 = packet.method_11169() == class_1299.field_6097 ? (entry == null ? null : new class_745(this.world, entry.method_2966())) : (class_745)packet.method_11169().method_5883((class_1937)this.world, class_3730.field_52444);
                        entity = class_7452;
                        if (entity == null) {
                            this.ignoreUnhandled(arg);
                        } else {
                            entity.method_31471(packet);
                            this.addEntitySafely(this.world, (class_1297)entity);
                            if (entity instanceof class_1657 && entry != null) {
                                this.playHandler.method_73234().put(packet.method_11164(), entry);
                            }
                        }
                    });
                } else if (arg instanceof class_2716) {
                    class_2716 packet = (class_2716)arg;
                    this.applyOnMain(arg, () -> packet.method_36548().forEach(id -> this.removeEntitySafely(this.world, id)));
                } else if (arg instanceof class_2684) {
                    class_2684 packet = (class_2684)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11155(packet));
                } else if (arg instanceof class_2743) {
                    class_2743 packet = (class_2743)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11132(packet));
                } else if (arg instanceof class_8042) {
                    class_8042 packet = (class_8042)arg;
                    for (class_2596 bundled : packet.method_48324()) {
                        bundled.method_65081((class_2547)this.proxy);
                    }
                } else if (arg instanceof class_2739) {
                    class_2739 packet = (class_2739)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11093(packet));
                } else if (arg instanceof class_2761) {
                    class_2761 packet = (class_2761)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11079(packet));
                } else if (arg instanceof class_2672) {
                    class_2672 packet = (class_2672)arg;
                    this.applyOnMain(arg, () -> {
                        class_6603 data = packet.method_38598();
                        int x = packet.method_11523();
                        int z = packet.method_11524();
                        this.world.method_2935().method_16020(x, z, data.method_38586(), data.method_38594(), data.method_38587(x, z));
                        class_638 chunkWorld = this.world;
                        class_634 chunkHandler = this.playHandler;
                        chunkWorld.method_38536(() -> {
                            ClientPlayNetworkHandlerAccessor accessor = (ClientPlayNetworkHandlerAccessor)chunkHandler;
                            accessor.sptest$readLightData(x, z, packet.method_38599(), false);
                            class_2818 loaded = chunkWorld.method_2935().method_12126(x, z, false);
                            if (loaded != null) {
                                accessor.sptest$scheduleRenderChunk(loaded, x, z);
                            }
                        });
                    });
                } else if (arg instanceof class_2676) {
                    class_2676 packet = (class_2676)arg;
                    this.applyOnMain(arg, () -> {
                        class_638 lightWorld = this.world;
                        class_634 lightHandler = this.playHandler;
                        lightWorld.method_38536(() -> ((ClientPlayNetworkHandlerAccessor)lightHandler).sptest$readLightData(packet.method_11558(), packet.method_11554(), packet.method_38600(), false));
                    });
                } else if (arg instanceof class_4282) {
                    class_4282 packet = (class_4282)arg;
                    this.applyOnMain(arg, () -> this.world.method_2935().method_20317(packet.method_20322(), packet.method_20323()));
                } else if (arg instanceof class_2666) {
                    class_2666 packet = (class_2666)arg;
                    this.applyOnMain(arg, () -> {
                        this.world.method_2935().method_2859(packet.comp_1726());
                        ((ClientPlayNetworkHandlerAccessor)this.playHandler).sptest$unloadChunk(packet);
                    });
                } else if (arg instanceof class_2626) {
                    class_2626 packet = (class_2626)arg;
                    this.applyOnMain(arg, () -> this.world.method_41928(packet.method_11309(), packet.method_11308(), 19));
                } else if (arg instanceof class_2637) {
                    class_2637 packet = (class_2637)arg;
                    this.applyOnMain(arg, () -> packet.method_30621((pos, state) -> this.world.method_41928(pos, state, 19)));
                } else if (arg instanceof class_8739) {
                    class_8739 packet = (class_8739)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_52800(packet));
                } else if (arg instanceof class_8738) {
                    class_8738 packet = (class_8738)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_52799(packet));
                } else if (arg instanceof class_10264) {
                    class_10264 packet = (class_10264)arg;
                    this.applyOnMain(arg, () -> {
                        class_1297 entity = this.world.method_8469(packet.comp_3223());
                        if (entity != null) {
                            entity.method_43389().method_43494(packet.comp_3224().comp_3148());
                            entity.method_60949(packet.comp_3224().comp_3148(), packet.comp_3224().comp_3150(), packet.comp_3224().comp_3151());
                            entity.method_18799(packet.comp_3224().comp_3149());
                            entity.method_24830(packet.comp_3225());
                        }
                    });
                } else if (arg instanceof class_2663) {
                    class_2663 packet = (class_2663)arg;
                    this.applyOnMain(arg, () -> {
                        class_1297 entity = packet.method_11469((class_1937)this.world);
                        if (entity != null && packet.method_11470() != 35 && packet.method_11470() != 21 && packet.method_11470() != 63) {
                            entity.method_5711(packet.method_11470());
                        }
                    });
                } else if (arg instanceof class_2616) {
                    class_2616 packet = (class_2616)arg;
                    int animationId = packet.method_11267();
                    if (animationId == 2) {
                        this.applyOnMain(arg, () -> {
                            class_1297 entity = this.world.method_8469(packet.method_11269());
                            if (entity instanceof class_1657) {
                                class_1657 sleepingPlayer = (class_1657)entity;
                                sleepingPlayer.method_7358(false, false);
                            }
                        });
                    } else if (animationId != 0 && animationId != 3 && animationId != 4 && animationId != 5) {
                        this.ignoreUnhandled(arg);
                    }
                } else if (arg instanceof class_2726) {
                    class_2726 packet = (class_2726)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11139(packet));
                } else if (arg instanceof class_2744) {
                    class_2744 packet = (class_2744)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11151(packet));
                } else if (arg instanceof class_2781) {
                    class_2781 packet = (class_2781)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11149(packet));
                } else if (arg instanceof class_2783) {
                    class_2783 packet = (class_2783)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11084(packet));
                } else if (arg instanceof class_2718) {
                    class_2718 packet = (class_2718)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11119(packet));
                } else if (arg instanceof class_2658) {
                    class_2658 packet = (class_2658)arg;
                    if (packet.comp_1646() instanceof class_8709 || packet.comp_1646() instanceof RegistrationPayload) {
                        this.applyOnMain(arg, () -> this.playHandler.method_52780(packet));
                    } else if (this.warnedPacketTypes.add("payload:" + String.valueOf(packet.comp_1646().method_56479()))) {
                        System.err.println("[Sptest-Alt] \u5927\u53f7\u540e\u53f0\u5ffd\u7565\u81ea\u5b9a\u4e49\u8d1f\u8f7d " + String.valueOf(packet.comp_1646().method_56479()));
                    }
                } else if (arg instanceof class_2703) {
                    class_2703 packet = (class_2703)arg;
                    this.applyOnMain(arg, () -> BackgroundPlayerState.applyPlayerList(this.playHandler, packet, this.player));
                } else if (arg instanceof class_7828) {
                    class_7828 packet = (class_7828)arg;
                    this.applyOnMain(arg, () -> BackgroundPlayerState.applyPlayerRemove(this.playHandler, packet));
                } else if (arg instanceof class_2724) {
                    class_2724 packet = (class_2724)arg;
                    this.applyOnMain(arg, () -> this.applyBackgroundRespawn(packet));
                } else if (arg instanceof class_8588) {
                    this.handleReconfiguration();
                } else if (arg instanceof class_5900) {
                    class_5900 packet = (class_5900)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11099(packet));
                } else if (arg instanceof class_7597) {
                    class_7597 packet = (class_7597)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_44763(packet));
                } else if (arg instanceof class_2751) {
                    class_2751 packet = (class_2751)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11144(packet));
                } else if (arg instanceof class_2736) {
                    class_2736 packet = (class_2736)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11159(packet));
                } else if (arg instanceof class_2757) {
                    class_2757 packet = (class_2757)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11118(packet));
                } else if (arg instanceof class_9006) {
                    class_9006 packet = (class_9006)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_55450(packet));
                } else if (arg instanceof class_2752) {
                    class_2752 packet = (class_2752)arg;
                    this.applyOnMain(arg, () -> this.playHandler.method_11080(packet));
                } else if (arg instanceof class_2629) {
                    class_2629 packet = (class_2629)arg;
                    this.applyOnMain(arg, () -> this.bossBars.handle(packet));
                } else if (!(arg instanceof class_2673 || arg instanceof class_7439 || arg instanceof class_5894 || arg instanceof class_5904 || arg instanceof class_5903 || arg instanceof class_5905 || arg instanceof class_5888 || arg instanceof class_2767 || arg instanceof class_2675 || arg instanceof class_2772 || arg instanceof class_2770 || arg instanceof class_2765)) {
                    this.ignoreUnhandled(arg);
                }
            }
            catch (Throwable t) {
                this.noteApplyFailure(arg, t);
            }
        }
        return null;
    }
}

