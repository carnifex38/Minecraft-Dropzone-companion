package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;

public class CompanionAssistOwnerGoal extends OwnerHurtTargetGoal {
    private final CompanionEntity companion;

    public CompanionAssistOwnerGoal(CompanionEntity companion) {
        super(companion);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        CombatStance stance = this.companion.getStance();
        return (stance == CombatStance.REACTIVE || stance == CombatStance.AGGRESSIVE) && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        CombatStance stance = this.companion.getStance();
        return (stance == CombatStance.REACTIVE || stance == CombatStance.AGGRESSIVE) && super.canContinueToUse();
    }
}
