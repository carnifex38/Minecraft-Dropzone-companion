package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;

public class CompanionDefendOwnerGoal extends OwnerHurtByTargetGoal {
    private final CompanionEntity companion;

    public CompanionDefendOwnerGoal(CompanionEntity companion) {
        super(companion);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        return this.companion.getStance() != CombatStance.PASSIVE && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getStance() != CombatStance.PASSIVE && super.canContinueToUse();
    }
}
