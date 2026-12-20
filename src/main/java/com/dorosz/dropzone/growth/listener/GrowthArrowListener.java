package com.dorosz.dropzone.growth.listener;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.data.GrowthRegistry;

import net.minecraft.world.entity.projectile.AbstractArrow;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class GrowthArrowListener {
    private GrowthArrowListener() {}

    @SubscribeEvent
    static void onArrowJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof AbstractArrow arrow)
                || !(arrow.getOwner() instanceof CompanionEntity shooter)
                || !GrowthRegistry.definitions().rules().enabled()) {
            return;
        }
        int pierceLevel = shooter.growthRuntime().active().arrowPierceLevel();
        if (pierceLevel > arrow.getPierceLevel()) {
            arrow.setPierceLevel((byte) pierceLevel);
        }
    }
}
