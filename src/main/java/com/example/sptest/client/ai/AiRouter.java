package com.example.sptest.client.ai;

import com.example.sptest.client.alt.AltManager;
import com.example.sptest.client.alt.AltSession;
import com.example.sptest.client.alt.AltTakeoverManager;
import com.example.sptest.client.world.WorldSwitchManager;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import net.minecraft.class_2556;
import net.minecraft.class_2556.class_7602;
import net.minecraft.class_310;
import net.minecraft.class_639;
import net.minecraft.class_7469;
import net.minecraft.class_7471;

/** Owns the agents and their chat routing on the Minecraft client thread. */
public final class AiRouter {

    private static final Map<String, AiAgent> AGENTS = new LinkedHashMap<>();
    private static final LinkedHashMap<Delivery, Boolean> RECENT = new LinkedHashMap<>();
    private static final LinkedHashMap<String, Long> LOCAL_OWNER_CHAT = new LinkedHashMap<>();
    private static final LinkedHashMap<UnsignedPublic, PublicDelivery> UNSIGNED_PUBLIC = new LinkedHashMap<>();
    private static final long DUPLICATE_WINDOW = TimeUnit.MILLISECONDS.toNanos(1200);
    private static final int MAX_RECENT = 256;
    private static final Pattern LEADING_ACCOUNT = Pattern.compile("^@?([A-Za-z0-9_]+)");
    private static final Pattern MENTION = Pattern.compile("(?<![A-Za-z0-9_])@([A-Za-z0-9_]+)");
    private static boolean wasUsable;

    private AiRouter() {
    }

    public static void tick(class_310 client) {
        AiChatHub.register();
        AiConfig cfg = AiConfig.get();
        boolean usable = cfg.isUsable();
        if (!usable && wasUsable) {
            stopAll();
        }
        wasUsable = usable;

        for (AiAgent agent : List.copyOf(AGENTS.values())) {
            AltSession session = agent.getSession();
            if (!isRoutable(session)) {
                detach(session);
            }
        }
        for (AltSession session : AltManager.getSessions()) {
            if (!isRoutable(session)) {
                continue;
            }
            try {
                AiAgent agent = agentFor(session);
                if (cfg.enabled) {
                    agent.tick();
                }
            } catch (RuntimeException e) {
                System.err.println("[Sptest-AI] " + session.getName() + " tick failed: " + e.getClass().getSimpleName());
                detach(session);
            }
        }
    }

    /** Permanent teardown for this ownership interval, before disconnect or foreground takeover. */
    public static void detach(AltSession session) {
        String name = key(session.getName());
        AiAgent agent = AGENTS.get(name);
        if (agent != null && agent.getSession() == session) {
            AGENTS.remove(name);
            RECENT.keySet().removeIf(delivery -> delivery.recipient() == session);
            UNSIGNED_PUBLIC.keySet().removeIf(delivery -> delivery.recipient() == session);
            agent.close();
        }
    }

    static boolean isPublicChat(class_7602 params) {
        return params != null && params.comp_919().method_40225(class_2556.field_11737);
    }

    /** Resolve the owner from the current local account rather than trusting a substituted sender name. */
    static String localOwnerName(String configuredOwner) {
        class_310 client = class_310.method_1551();
        if (client == null || !client.method_18854() || AltTakeoverManager.isActive() || client.method_1548() == null) return null;
        String actual = client.method_1548().method_1676();
        return actual != null && actual.equalsIgnoreCase(configuredOwner) ? actual : null;
    }

    static UUID localOwnerId(AltSession recipient, String owner) {
        class_310 client = class_310.method_1551();
        if (client == null || client.field_1724 == null || WorldSwitchManager.isInSinglePlayer()
                || WorldSwitchManager.isEnteringSinglePlayer() || !owner.equalsIgnoreCase(client.field_1724.method_7334().name())) return null;
        var handler = client.method_1562();
        var server = handler == null ? null : handler.method_45734();
        if (server == null || server.field_3761 == null || !class_639.method_36224(server.field_3761)) return null;
        var address = class_639.method_2950(server.field_3761);
        String key = AltSession.aiServerKey(address.method_2952(), address.method_2954());
        if (key == null || !key.equals(recipient.aiServerKey())) return null;
        UUID id = client.field_1724.method_5667();
        return protocolIdentity(recipient, owner, id) ? id : null;
    }

    private static boolean protocolIdentity(AltSession recipient, String sender, UUID id) {
        var handler = recipient.getPlayHandler();
        var entry = handler == null || id == null ? null : handler.method_2871(id);
        return entry != null && sender.equalsIgnoreCase(entry.method_2966().name());
    }

    /** The main chat screen supplies the actual local account, not a name parsed from chat. */
    public static void offerLocal(String sender, String message) {
        AiConfig cfg = AiConfig.get();
        String actual = cfg.enabled ? localOwnerName(cfg.ownerName) : null;
        if (actual == null || !actual.equalsIgnoreCase(sender) || message == null) return;
        String body = message.strip();
        var leading = LEADING_ACCOUNT.matcher(body);
        AltSession recipient = leading.find() ? AltManager.getSession(leading.group(1)) : null;
        if (recipient == null && !AiAgent.unaddress(body, cfg.displayName).equals(body)) {
            for (AltSession session : AltManager.getSessions()) {
                if (isRoutable(session)) {
                    recipient = session;
                    break;
                }
            }
        }
        if (recipient == null || !isRoutable(recipient)) return;
        LOCAL_OWNER_CHAT.putLast(body, System.nanoTime());
        if (LOCAL_OWNER_CHAT.size() > MAX_RECENT) LOCAL_OWNER_CHAT.pollFirstEntry();
        agentFor(recipient).acceptChat(actual, body, true, true, localOwnerId(recipient, actual));
    }

    /** 服务器把私聊转成了系统消息，这里还原成主人的一条发言。 */
    public static void offerWhisper(AltSession session, String sender, String body) {
        AiConfig cfg = AiConfig.get();
        if (!cfg.enabled || session == null || sender == null || body == null || body.isBlank()) return;
        if (!isRoutable(session)) return;
        boolean owner = sender.equalsIgnoreCase(cfg.ownerName);
        agentFor(session).acceptWhisper(sender, body.strip(), owner, owner ? localOwnerId(session, sender) : null);
    }

    /** Only protocol player chat reaches here, never formatted GAME/system text. */
    public static void offer(AltSession source, String sender, class_7471 message, class_7602 params) {
        AiConfig cfg = AiConfig.get();
        if (!cfg.enabled || message == null || sender == null || sender.isBlank()
                || message.method_46293() || !message.comp_981().method_45087()
                || AltManager.getSession(sender) != null) {
            return;
        }
        if (source != null && AltManager.getSession(source.getName()) != source) {
            return;
        }
        String body = message.method_44862().strip();
        if (body.isEmpty()) {
            return;
        }

        AltSession recipient;
        boolean addressed;
        boolean incomingPrivate = source != null && params != null
                && params.comp_919().method_40225(class_2556.field_39799);
        if (incomingPrivate) {
            recipient = source;
            addressed = true;
        } else if (isPublicChat(params)) {
            if (sender.equalsIgnoreCase(cfg.ownerName)) {
                Long sentAt = LOCAL_OWNER_CHAT.get(body);
                if (sentAt != null && System.nanoTime() - sentAt < TimeUnit.SECONDS.toNanos(5)) return;
            }
            var leading = LEADING_ACCOUNT.matcher(body);
            recipient = leading.find() ? AltManager.getSession(leading.group(1)) : null;
            if (recipient == null) {
                var mentions = MENTION.matcher(body);
                while (mentions.find()) {
                    AltSession named = AltManager.getSession(mentions.group(1));
                    if (named != null) {
                        if (recipient != null && recipient != named) {
                            return; // No leading addressee and more than one explicit mention.
                        }
                        recipient = named;
                    }
                }
            }
            addressed = recipient != null;
            if (recipient == null) {
                String alias = cfg.displayName;
                addressed = alias != null && !alias.isBlank() && key(body).contains(key(alias));
                if (!addressed && count() != 1) {
                    return;
                }
                // A shared display name selects one eligible alt in connection order.
                for (AltSession session : AltManager.getSessions()) {
                    if (isRoutable(session)) {
                        recipient = session;
                        break;
                    }
                }
            }
        } else {
            return;
        }

        if (recipient == null || !isRoutable(recipient)) return;
        boolean owner = sender.equalsIgnoreCase(cfg.ownerName);
        UUID senderId = message.method_46292();
        boolean verified = source == recipient && protocolIdentity(recipient, sender, senderId);
        // Do not let an earlier copy from another connection consume the recipient's verified owner delivery.
        if (owner && !verified) return;
        if (!isDuplicate(source, recipient, message, body, incomingPrivate)) {
            agentFor(recipient).acceptChat(sender, body, addressed, verified, owner ? senderId : null);
        }
    }

    private static boolean isDuplicate(AltSession source, AltSession recipient, class_7471 message,
                                       String body, boolean incomingPrivate) {
        if (message.method_46294()) {
            Delivery delivery = new Delivery(recipient, message.comp_1084());
            if (RECENT.putLast(delivery, true) != null) {
                return true;
            }
            if (RECENT.size() > MAX_RECENT) {
                RECENT.pollFirstEntry();
            }
            return false;
        }
        if (incomingPrivate) {
            return false; // Only the recipient's connection observes this message.
        }
        UnsignedPublic key = new UnsignedPublic(recipient, message.method_46292(), body);
        long now = System.nanoTime();
        PublicDelivery previous = UNSIGNED_PUBLIC.get(key);
        if (previous != null && now - previous.at() < DUPLICATE_WINDOW && previous.feeds().add(source)) {
            return true; // A copy from a different connection; repeats on the same feed remain valid.
        }
        Set<AltSession> feeds = new HashSet<>();
        feeds.add(source); // null denotes Fabric chat from the foreground connection.
        UNSIGNED_PUBLIC.putLast(key, new PublicDelivery(now, feeds));
        if (UNSIGNED_PUBLIC.size() > MAX_RECENT) {
            UNSIGNED_PUBLIC.pollFirstEntry();
        }
        return false;
    }

    public static List<AiAgent> agents() {
        return List.copyOf(AGENTS.values());
    }

    public static AiAgent get(String name) {
        AiAgent agent = name == null ? null : AGENTS.get(key(name));
        return agent != null && isRoutable(agent.getSession()) ? agent : null;
    }

    public static void stopAll() {
        for (AiAgent agent : AGENTS.values()) {
            agent.stop();
        }
    }

    public static int count() {
        int count = 0;
        for (AltSession session : AltManager.getSessions()) {
            if (isRoutable(session)) {
                count++;
            }
        }
        return count;
    }

    private static AiAgent agentFor(AltSession session) {
        String name = key(session.getName());
        AiAgent agent = AGENTS.get(name);
        if (agent != null && agent.getSession() != session) {
            detach(agent.getSession());
            agent = null;
        }
        if (agent == null) {
            agent = new AiAgent(session);
            AGENTS.put(name, agent);
        }
        return agent;
    }

    private static boolean isRoutable(AltSession session) {
        if (AltManager.getSession(session.getName()) != session || !session.isJoined()) return false;
        if (session.canUseAiControls()) return true;
        AiAgent agent = AGENTS.get(key(session.getName()));
        return agent != null && agent.getSession() == session && agent.retainsTravel();
    }

    private static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    private record Delivery(AltSession recipient, class_7469 signature) {
    }

    private record UnsignedPublic(AltSession recipient, UUID sender, String body) {
    }

    private record PublicDelivery(long at, Set<AltSession> feeds) {
    }
}
