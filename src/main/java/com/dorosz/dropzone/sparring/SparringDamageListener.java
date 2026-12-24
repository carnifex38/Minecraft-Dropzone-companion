package com.dorosz.dropzone.sparring;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class SparringDamageListener {
    private SparringDamageListener() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        if (event.getSource().getDirectEntity() instanceof FireworkRocketEntity rocket
                && rocket.getPersistentData().getBoolean(SparringBellBlockEntity.CELEBRATION_ROCKET_TAG)) {
            event.setCanceled(true);
            return;
        }
        if (SparringEngagement.judge(event.getSource().getEntity(), victim) == SparringRole.Blow.REFUSED) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDamagePre(LivingDamageEvent.Pre event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()
                || !SparringEngagement.isFighting(victim)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        event.setNewDamage(SparringRole.damageKeepingAboveYielding(event.getNewDamage(), victim.getHealth(), victim.getAbsorptionAmount()));
    }
}
