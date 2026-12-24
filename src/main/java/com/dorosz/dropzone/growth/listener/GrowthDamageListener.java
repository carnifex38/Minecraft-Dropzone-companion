package com.dorosz.dropzone.growth.listener;

import java.util.UUID;

import com.dorosz.dropzone.sparring.SparringEngagement;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.effect.ActiveGrowth;
import com.dorosz.dropzone.growth.effect.ConditionFacts;
import com.dorosz.dropzone.growth.effect.DamageComposition;
import com.dorosz.dropzone.growth.effect.GrowthBoards;
import com.dorosz.dropzone.growth.effect.GrowthFacts;
import com.dorosz.dropzone.growth.effect.GrowthRuntime;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class GrowthDamageListener {
    private GrowthDamageListener() {}

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof CompanionEntity attacker) || !isServerSideAndEnabled(attacker)) {
            return;
        }
        LivingEntity target = event.getEntity();
        GrowthRuntime runtime = attacker.growthRuntime();
        ActiveGrowth active = runtime.active();
        long now = attacker.level().getGameTime();
        UUID owner = attacker.getOwnerUUID();
        double markBonus = owner == null ? 0.0D : GrowthBoards.MARKS.bonusFor(target.getId(), owner, now);
        if (active.isInert() && markBonus == 0.0D) {
            return;
        }
        ConditionFacts facts = GrowthFacts.forHit(attacker, target, runtime.timers());
        double enemyRadius = active.enemyScanRadius();
        int enemies = enemyRadius > 0.0D ? GrowthFacts.enemiesNear(attacker, enemyRadius) : 0;
        double bonus = DamageComposition.cappedBonus(
                active.dealtBonus(facts, enemies, runtime.timers(), now) + markBonus, GrowthRegistry.definitions().rules().maxDamageBonus());
        if (bonus > 0.0D) {
            event.setAmount((float) (event.getAmount() * DamageComposition.dealtMultiplier(bonus)));
        }
    }

    @SubscribeEvent
    static void onDamageTakenPre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof CompanionEntity victim) || !isServerSideAndEnabled(victim)) {
            return;
        }
        UUID owner = victim.getOwnerUUID();
        boolean auraNearby = owner != null && GrowthBoards.AURAS.hasCarriers(owner);
        GrowthRuntime runtime = victim.growthRuntime();
        ActiveGrowth active = runtime.active();
        if (active.takenTerms().length == 0 && !auraNearby) {
            return;
        }
        long now = victim.level().getGameTime();
        double reduction = active.takenReduction(
                GrowthFacts.forTaken(victim),
                tagId -> GrowthFacts.sourceIsInTag(event.getSource(), tagId),
                runtime.timers(),
                now
        );
        if (auraNearby) {
            reduction += GrowthBoards.AURAS.reductionFor(owner, carrierId -> distanceSquaredToCarrier(victim, carrierId));
        }
        if (reduction > 0.0D) {
            double cap = GrowthRegistry.definitions().rules().maxDamageReduction();
            event.setNewDamage((float) (event.getNewDamage() * DamageComposition.takenMultiplier(reduction, cap)));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDamageTakenPreLethal(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof CompanionEntity victim) || !isServerSideAndEnabled(victim)) {
            return;
        }
        GrowthRuntime runtime = victim.growthRuntime();
        ActiveGrowth.SurviveSpec survive = runtime.active().surviveLethal();
        if (survive == null || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        long now = victim.level().getGameTime();
        if (!runtime.timers().isSurviveReady(now)
                || !DamageComposition.isLethal(event.getNewDamage(), victim.getHealth(), victim.getAbsorptionAmount())) {
            return;
        }
        event.setNewDamage(DamageComposition.damageLeavingHealth(victim.getHealth(), victim.getAbsorptionAmount(), survive.leaveHealth()));
        runtime.timers().recordSurvived(survive, now);
    }

    @SubscribeEvent
    static void onDamageLanded(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof CompanionEntity attacker) || !isServerSideAndEnabled(attacker)
                || event.getNewDamage() <= 0.0F) {
            return;
        }
        attacker.growthRuntime().onLandedHit(attacker, event.getEntity(), event.getNewDamage(), attacker.level().getGameTime());
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof CompanionEntity killer && isServerSideAndEnabled(killer)) {
            killer.growthRuntime().onKill(killer.level().getGameTime());
        }
        GrowthBoards.MARKS.clearTarget(event.getEntity().getId());
    }

    private static boolean isServerSideAndEnabled(CompanionEntity companion) {
        return !companion.level().isClientSide() && GrowthRegistry.definitions().rules().enabled();
    }

    private static double distanceSquaredToCarrier(CompanionEntity victim, int carrierId) {
        return victim.level().getEntity(carrierId) instanceof CompanionEntity carrier && carrier.isAlive()
                && SparringEngagement.mayShelter(carrier, victim)
                ? victim.distanceToSqr(carrier)
                : Double.POSITIVE_INFINITY;
    }
}
