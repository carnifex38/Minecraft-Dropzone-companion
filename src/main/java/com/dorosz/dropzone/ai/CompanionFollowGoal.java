package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;

/**
 * Vanilla FollowOwnerGoal already handles "has an owner, isn't sitting/leashed, is far enough
 * away" - we only add the mode gate on top, so WANDER/STAY can suppress following even while
 * owned and in range. super.canUse()/canContinueToUse() still populate FollowOwnerGoal's own
 * private owner field for its tick()/stop() to use, so we must call them (not reimplement).
 */
public class CompanionFollowGoal extends FollowOwnerGoal {
    private final CompanionEntity companion;

    public CompanionFollowGoal(CompanionEntity companion, double speedModifier, float startDistance, float stopDistance) {
        super(companion, speedModifier, startDistance, stopDistance);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        return this.companion.getMode() == CompanionMode.FOLLOW && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getMode() == CompanionMode.FOLLOW && super.canContinueToUse();
    }
}
