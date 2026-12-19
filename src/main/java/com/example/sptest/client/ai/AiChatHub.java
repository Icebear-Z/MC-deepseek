package com.example.sptest.client.ai;

import com.example.sptest.client.world.WorldSwitchManager;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.class_310;

/** Ingress for player chat accepted by the foreground client's vanilla handler. */
public final class AiChatHub {
    private static boolean registered;

    private AiChatHub() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        ClientReceiveMessageEvents.CHAT.register((text, message, sender, params, receivedAt) -> {
            class_310 client = class_310.method_1551();
            if (!client.method_18854() || WorldSwitchManager.isInSinglePlayer()
                    || WorldSwitchManager.isEnteringSinglePlayer() || !AiRouter.isPublicChat(params)
                    || message == null || sender == null || !sender.id().equals(message.method_46292())
                    || (message.method_46294() && message.method_44748(receivedAt))) {
                return;
            }
            AiRouter.offer(null, sender.name(), message, params);
        });
        registered = true;
    }
}
