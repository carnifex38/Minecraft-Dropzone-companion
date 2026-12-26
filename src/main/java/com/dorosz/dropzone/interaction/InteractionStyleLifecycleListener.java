package com.dorosz.dropzone.interaction;

import com.dorosz.dropzone.Dropzone;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class InteractionStyleLifecycleListener {
    private InteractionStyleLifecycleListener() {
    }

    @SubscribeEvent
    static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        InteractionStyles.clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        InteractionStyles.clearAll();
    }
}
