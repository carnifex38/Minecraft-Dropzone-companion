package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;

public class CompanionSelfDefenseGoal extends HurtByTargetGoal {
    private final CompanionEntity companion;

    public CompanionSelfDefenseGoal(CompanionEntity companion) {
        super(companion);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getStance() == CombatStance.PASSIVE || !super.canUse()) {
            return false;
        }
        LivingEntity attacker = this.companion.getLastHurtByMob();

        return attacker == null || this.companion.wantsToAttack(attacker, this.companion);
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getStance() != CombatStance.PASSIVE && super.canContinueToUse();
    }
}
