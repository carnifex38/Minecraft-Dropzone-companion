package com.dorosz.dropzone.ai.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;

final class CompanionAllies {

    private CompanionAllies() {}

    static List<LivingEntity> hurtFirst(CompanionEntity companion, double radius) {
        List<LivingEntity> allies = around(companion, radius, true);
        allies.sort(Comparator.comparingDouble(ally -> ally.getHealth() / Math.max(1.0F, ally.getMaxHealth())));
        return allies;
    }

    static List<LivingEntity> ownerFirst(CompanionEntity companion, double radius) {
        List<LivingEntity> allies = around(companion, radius, false);
        LivingEntity owner = companion.getOwner();
        allies.sort(Comparator.<LivingEntity>comparingInt(ally -> ally == owner ? 0 : ally == companion ? 2 : 1)
                .thenComparingDouble(companion::distanceToSqr));
        return allies;
    }

    private static List<LivingEntity> around(CompanionEntity companion, double radius, boolean hurtOnly) {
        List<LivingEntity> found = new ArrayList<>();
        if (!hurtOnly || isHurt(companion)) {
            found.add(companion);
        }
        List<LivingEntity> nearby = companion.level().getEntitiesOfClass(
                LivingEntity.class,
                companion.getBoundingBox().inflate(radius),
                other -> other != companion && other.isAlive() && !other.isSpectator() && (!hurtOnly || isHurt(other)) && companion.isAlliedTo(other)
        );
        for (LivingEntity candidate : nearby) {
            if (companion.getSensing().hasLineOfSight(candidate)) {
                found.add(candidate);
            }
        }
        return found;
    }

    private static boolean isHurt(LivingEntity entity) {
        return entity.getHealth() < entity.getMaxHealth();
    }
}
