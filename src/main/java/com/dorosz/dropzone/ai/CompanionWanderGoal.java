package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;

/**
 * Vanilla's random-stroll trigger (chance-per-tick, avoids water) gated behind mode == WANDER,
 * so an owned companion only roams when explicitly told to, instead of wandering any time
 * FollowOwnerGoal/SitWhenOrderedToGoal happen not to be active.
 */
public class CompanionWanderGoal extends WaterAvoidingRandomStrollGoal {
    private final CompanionEntity companion;

    public CompanionWanderGoal(CompanionEntity companion, double speedModifier) {
        super(companion, speedModifier);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        return this.companion.getMode() == CompanionMode.WANDER && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getMode() == CompanionMode.WANDER && super.canContinueToUse();
    }
}
