package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;

public class CompanionFollowGoal extends FollowOwnerGoal {
    private final CompanionEntity companion;

    public CompanionFollowGoal(CompanionEntity companion, double speedModifier, float startDistance, float stopDistance) {
        super(companion, speedModifier, startDistance, stopDistance);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getMode() != CompanionMode.FOLLOW) {
            return false;
        }
        return super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getMode() == CompanionMode.FOLLOW && super.canContinueToUse();
    }
}
