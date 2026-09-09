package com.dorosz.dropzone.chat;

import com.dorosz.dropzone.Dropzone;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class ConversationStateLifecycleListener {
    private ConversationStateLifecycleListener() {}

    @SubscribeEvent
    static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        ConversationState.clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ConversationState.clearAll();
    }
}
