package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;

/**
 * Vanilla OwnerHurtTargetGoal already targets whatever the owner is currently attacking
 * (owner.getLastHurtMob()) - we only add the stance gate on top. This is the piece that
 * distinguishes REACTIVE ("joins fights the owner starts") from DEFENSIVE ("only responds to
 * being attacked") - active only at REACTIVE and AGGRESSIVE.
 */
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
}
