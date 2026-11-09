package com.dorosz.dropzone.social.notice;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.chat.NearbyCompanionResolver;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class CompanionNoticeListener {
    private CompanionNoticeListener() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onCanPlayerSleep(CanPlayerSleepEvent event) {
        if (event.getProblem() != null) {
            return;
        }
        for (CompanionEntity companion : NearbyCompanionResolver.ownedNearby(event.getEntity())) {
            companion.noticing().onOwnerWentToBed();
        }
    }

    @SubscribeEvent
    static void onPlayerWakeUp(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !NoticePlanner.isDaytime(player.serverLevel().getDayTime())) {
            return;
        }
        for (CompanionEntity companion : NearbyCompanionResolver.ownedNearby(player)) {
            companion.noticing().onOwnerWokeUp();
        }
    }

    @SubscribeEvent
    static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        NoticeFloor.clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        NoticeFloor.clearAll();
    }
}
