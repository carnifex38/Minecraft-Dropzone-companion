package com.dorosz.dropzone.ranger;

import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

final class AnimalCopyTetherGoal extends Goal {
    private final Mob copy;
    private final UUID companionId;
    private int ticksUntilCheck = AnimalCopyKeeper.CHECK_INTERVAL_TICKS;

    AnimalCopyTetherGoal(Mob copy, UUID companionId) {
        this.copy = copy;
        this.companionId = companionId;
    }

    @Override
    public boolean canUse() {
        return true;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (--this.ticksUntilCheck > 0) {
            return;
        }
        this.ticksUntilCheck = AnimalCopyKeeper.CHECK_INTERVAL_TICKS;
        CompanionEntity companion = AnimalCopyKeeper.findCompanion(this.copy, this.companionId);
        if (companion == null || !this.copy.getUUID().equals(companion.getAnimalCopyId())) {
            this.copy.discard();
        }
    }
}
