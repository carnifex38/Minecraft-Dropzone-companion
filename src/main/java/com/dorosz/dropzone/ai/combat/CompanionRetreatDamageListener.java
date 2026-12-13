package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class CompanionRetreatDamageListener {
    private CompanionRetreatDamageListener() {}

    @SubscribeEvent
    static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof CompanionEntity companion
                && companion.isEmergencyRetreating()
                && event.getSource().getEntity() != null) {
            event.setNewDamage(event.getNewDamage() * CompanionEmergencyRetreatGoal.RETREAT_DAMAGE_FRACTION);
        }
    }
}
