package com.dorosz.dropzone.ai.social;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.monster.Monster;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class CompanionKillBarkListener {
    private CompanionKillBarkListener() {}

    @SubscribeEvent
    static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Monster monster)) {
            return;
        }
        if (event.getSource().getEntity() instanceof CompanionEntity companion) {
            companion.tryBark("event.mob_defeated", monster.getType().getDescription().getString());
        }
    }
}
