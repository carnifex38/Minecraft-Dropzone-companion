package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;

/**
 * M4 (Idle Base Life) - idle wandering for a companion stationed at home with nothing else to do.
 * Deliberately a thin SIBLING of CompanionWanderGoal, not that class widened to also accept HOME -
 * HOME must stay bounded to HomeRadius specifically, distinct from WANDER's own separate
 * wander-area radius (Bounded Wander) even though both are now restriction-bounded the same way;
 * conflating the two into one class via an internal branch would be worse than two crisp
 * single-purpose classes, the same "one goal, one question" precedent
 * CompanionFollowGoal/CompanionWanderGoal already establish.
 *
 * No HomeRadius-bounding logic needed here at all: CompanionEntity.syncMovementRestriction()
 * keeps the real vanilla Mob.restrictTo(homePos, homeRadius) primitive in sync every tick while
 * mode == HOME, and WaterAvoidingRandomStrollGoal's own candidate generation (LandRandomPos/
 * RandomPos, confirmed via decompiled source) already reads the mob's live restrictCenter/
 * restrictRadius fields directly - so this goal is automatically always within the CURRENT
 * HomeRadius, including immediately after the player drags the radius slider mid-session, with
 * zero extra code.
 */
public class CompanionHomeWanderGoal extends WaterAvoidingRandomStrollGoal {
    private final CompanionEntity companion;

    public CompanionHomeWanderGoal(CompanionEntity companion, double speedModifier) {
        super(companion, speedModifier);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        return this.companion.getMode() == CompanionMode.HOME && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getMode() == CompanionMode.HOME && super.canContinueToUse();
    }
}
