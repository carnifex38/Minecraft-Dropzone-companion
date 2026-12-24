package com.dorosz.dropzone.config;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.sparring.SparringEngagement;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class CompanionDamageScaleListener {
    private CompanionDamageScaleListener() {}

    @SubscribeEvent
    static void onDamagePre(LivingDamageEvent.Pre event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || SparringEngagement.isFighting(victim)) {
            return;
        }
        float damage = event.getNewDamage();
        if (event.getSource().getEntity() instanceof CompanionEntity) {
            damage = ServerRules.scaledDamage(damage, DropzoneServerConfig.damageDealt());
        }
        if (victim instanceof CompanionEntity) {
            damage = ServerRules.scaledDamage(damage, DropzoneServerConfig.damageTaken());
        }
        if (damage != event.getNewDamage()) {
            event.setNewDamage(damage);
        }
    }
}
