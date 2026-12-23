package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.HomeDuty;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

public class CompanionDefendHomeGoal extends NearestAttackableTargetGoal<LivingEntity> {
    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    public CompanionDefendHomeGoal(CompanionEntity companion) {
        super(companion, LivingEntity.class, 10, true, false,
                candidate -> NeutralMobRules.isHostileKind(candidate) && NeutralMobRules.mayHunt(candidate, companion));
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    @Override
    protected double getFollowDistance() {
        return CompanionEntity.MAX_HOME_RADIUS;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getMode() != CompanionMode.HOME
                || !this.companion.isDutyEnabled(HomeDuty.DEFEND_HOME)
                || this.companion.getStance() == CombatStance.PASSIVE
                || !super.canUse()) {
            return false;
        }

        if (this.target != null && !this.companion.isWithinRestriction(this.target.blockPosition())) {
            return false;
        }
        return this.target == null || this.threatSensor.isEffectivelyEngageable(this.target);
    }

    @Override
    public boolean canContinueToUse() {
        if (this.companion.getMode() != CompanionMode.HOME
                || !this.companion.isDutyEnabled(HomeDuty.DEFEND_HOME)
                || this.companion.getStance() == CombatStance.PASSIVE) {
            return false;
        }

        LivingEntity target = this.companion.getTarget();
        if (target == null || !this.companion.canAttack(target)) {
            return false;
        }

        return this.companion.isWithinRestriction(target.blockPosition());
    }
}
