package com.dorosz.dropzone.ranger;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.Mob;

final class AnimalCopyRecovery {
    static final float HEALTH_PER_CHECK = 0.5F;
    static final int QUIET_TICKS = 100;

    private AnimalCopyRecovery() {}

    static void recover(Mob copy, CompanionEntity companion) {
        if (copy.getHealth() < copy.getMaxHealth() && isOutOfCombat(copy, companion)) {
            copy.heal(HEALTH_PER_CHECK);
        }
    }

    static boolean isOutOfCombat(Mob copy, CompanionEntity companion) {
        return copy.getTarget() == null
                && companion.getTarget() == null
                && copy.tickCount - copy.getLastHurtByMobTimestamp() > QUIET_TICKS
                && copy.tickCount - copy.getLastHurtMobTimestamp() > QUIET_TICKS;
    }
}
