package com.dorosz.dropzone.growth.effect;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;

public final class GrowthFacts {
    public static final int OUT_OF_COMBAT_TICKS = 100;

    private static final Map<String, TagKey<DamageType>> DAMAGE_TAGS = new ConcurrentHashMap<>();

    private GrowthFacts() {}

    public static double ownerDistanceSquared(CompanionEntity companion) {
        LivingEntity owner = companion.getOwner();
        if (owner == null || owner.level() != companion.level()) {
            return ConditionFacts.NO_OWNER_DISTANCE;
        }
        return companion.distanceToSqr(owner);
    }

    public static double healthFraction(LivingEntity entity) {
        float maxHealth = entity.getMaxHealth();
        return maxHealth <= 0.0F ? 1.0D : entity.getHealth() / maxHealth;
    }

    public static boolean isOutOfCombat(CompanionEntity companion) {
        int now = companion.tickCount;
        return companion.getTarget() == null
                && isQuiet(now, companion.getLastHurtByMobTimestamp())
                && isQuiet(now, companion.getLastHurtMobTimestamp());
    }

    private static boolean isQuiet(int now, int lastEventTick) {
        return lastEventTick == 0 || now - lastEventTick > OUT_OF_COMBAT_TICKS;
    }

    public static ConditionFacts forHit(CompanionEntity attacker, LivingEntity target, GrowthTimers timers) {
        return new ConditionFacts(
                healthFraction(attacker),
                target.getMaxHealth(),
                !timers.hasHit(target.getId()),
                ownerDistanceSquared(attacker),
                false
        );
    }

    public static ConditionFacts forTaken(CompanionEntity victim) {
        return ConditionFacts.forTick(healthFraction(victim), ownerDistanceSquared(victim), isOutOfCombat(victim));
    }

    public static int enemiesNear(CompanionEntity companion, double radius) {
        double radiusSquared = radius * radius;
        AABB area = companion.getBoundingBox().inflate(radius);
        return companion.level()
                .getEntitiesOfClass(LivingEntity.class, area, entity -> entity instanceof Enemy && entity.isAlive()
                        && entity.distanceToSqr(companion) <= radiusSquared)
                .size();
    }

    public static boolean sourceIsInTag(DamageSource source, String tagId) {
        TagKey<DamageType> tag = DAMAGE_TAGS.computeIfAbsent(tagId, GrowthFacts::damageTag);
        return source.is(tag);
    }

    private static TagKey<DamageType> damageTag(String tagId) {
        @Nullable ResourceLocation id = ResourceLocation.tryParse(tagId);
        return TagKey.create(Registries.DAMAGE_TYPE, id == null ? ResourceLocation.withDefaultNamespace("empty") : id);
    }
}
