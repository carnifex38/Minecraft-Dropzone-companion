package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;

/**
 * Vanilla's random-stroll trigger (chance-per-tick, avoids water) gated behind mode == WANDER,
 * so an owned companion only roams when explicitly told to, instead of wandering any time
 * FollowOwnerGoal/SitWhenOrderedToGoal happen not to be active.
 *
 * Bounded Wander - zero code changes needed here, the same real finding M4's
 * CompanionHomeWanderGoal already proved for HOME: the real vanilla candidate generation
 * WaterAvoidingRandomStrollGoal itself uses (RandomPos/LandRandomPos) already checks
 * Mob.isWithinRestriction() internally on every candidate it generates. CompanionEntity's own
 * syncMovementRestriction() keeps a live restrictTo(wanderAnchor, wanderRadius) in place whenever
 * mode == WANDER, so this goal is transparently bounded to that area the instant it exists,
 * with nothing to add here.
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
