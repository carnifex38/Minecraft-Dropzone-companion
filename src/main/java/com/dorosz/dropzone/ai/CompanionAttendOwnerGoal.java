package com.dorosz.dropzone.ai;

import java.util.EnumSet;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionAttendOwnerGoal extends Goal {
    private final CompanionEntity companion;

    public CompanionAttendOwnerGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.shouldStandStill();
    }

    @Override
    public boolean canContinueToUse() {
        return this.shouldStandStill();
    }

    @Override
    public void start() {
        this.companion.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (!this.companion.getNavigation().isDone()) {
            this.companion.getNavigation().stop();
        }
    }

    private boolean shouldStandStill() {
        if (this.companion.isSleeping()) {
            return false;
        }
        LivingEntity target = this.companion.getTarget();
        if (target != null && target.isAlive()) {
            return false;
        }
        return this.companion.getLastHurtByMob() == null && this.companion.attention().viewer() != null;
    }
}
