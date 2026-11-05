package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;

public class CompanionFinishAttackersGoal extends NearestAttackableTargetGoal<Monster> {

    public static final double FINISH_RANGE = 24.0D;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    public CompanionFinishAttackersGoal(CompanionEntity companion) {
        super(companion, Monster.class, 10, true, false, hostile -> hostile instanceof Mob mob && mob.getTarget() == companion);
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    @Override
    protected double getFollowDistance() {
        return FINISH_RANGE;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getStance() == CombatStance.PASSIVE
                || this.companion.getTarget() != null
                || !super.canUse()) {
            return false;
        }
        if (this.target == null || !this.threatSensor.isEffectivelyEngageable(this.target)) {
            return false;
        }
        this.companion.debugCombatLog("finishAttackers: {} is still targeting the companion - engaging it", this.target);
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getStance() != CombatStance.PASSIVE && super.canContinueToUse();
    }
}
