package com.dorosz.dropzone.growth.listener;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.effect.GrowthBoards;
import com.dorosz.dropzone.growth.effect.GrowthRuntime;
import com.dorosz.dropzone.social.RelationshipTierChangeEvent;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class GrowthLifecycleListener {
    private GrowthLifecycleListener() {}

    @SubscribeEvent
    static void onCompanionJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof CompanionEntity companion) {
            companion.growthRuntime().refreshIfStale(companion);
        }
    }

    @SubscribeEvent
    static void onCompanionLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof CompanionEntity companion) {
            companion.growthRuntime().detach();
        }
    }

    @SubscribeEvent
    static void onTierChange(RelationshipTierChangeEvent event) {
        event.companion().growthRuntime().refreshIfStale(event.companion());
    }

    @SubscribeEvent
    static void onCompanionTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof CompanionEntity companion && !companion.level().isClientSide()
                && (companion.tickCount + companion.getId()) % GrowthRuntime.TICK_PERIOD == 0) {
            companion.growthRuntime().tickSecond(companion);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        GrowthBoards.clear();
    }
}
