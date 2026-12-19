package com.dorosz.dropzone.social.conversation;

import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionConversation;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class ConversationListener {
    private static final float SCARE_MAX_HEALTH = 4.0F;

    private ConversationListener() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBlockBroken(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            OwnerActivity.recordBlockBroken(player.getUUID(), player.serverLevel().getGameTime());
        }
    }

    @SubscribeEvent
    static void onPlayerDamaged(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player
                && !(player instanceof FakePlayer)
                && player.gameMode.isSurvival()
                && player.getHealth() > 0.0F
                && player.getHealth() <= SCARE_MAX_HEALTH) {
            CompanionConversation.recordAdventure(
                    player.serverLevel(), player.getUUID(), AdventureEvent.Kind.SCARE, CompanionConversation.PRIORITY_SCARE,
                    player.getName().getString(), Optional.empty(), player.blockPosition());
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
