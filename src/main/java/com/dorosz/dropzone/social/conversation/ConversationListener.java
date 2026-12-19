package com.dorosz.dropzone.social.conversation;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class ConversationListener {
    private ConversationListener() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBlockBroken(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            OwnerActivity.recordBlockBroken(player.getUUID(), player.serverLevel().getGameTime());
        }
    }

    @SubscribeEvent
    static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        ConversationBook.clear(event.getEntity().getUUID());
        OwnerActivity.clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ConversationBook.clearAll();
        OwnerActivity.clearAll();
    }
}
