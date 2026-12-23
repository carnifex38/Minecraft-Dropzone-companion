package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

public class CompanionHuntHostilesGoal extends NearestAttackableTargetGoal<LivingEntity> {

    private static final double HUNT_RANGE = 16.0D;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    public CompanionHuntHostilesGoal(CompanionEntity companion) {
        super(companion, LivingEntity.class, 10, true, false,
                candidate -> NeutralMobRules.isHostileKind(candidate) && NeutralMobRules.mayHunt(candidate, companion));
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    @Override
    protected double getFollowDistance() {
        return HUNT_RANGE;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getStance() != CombatStance.AGGRESSIVE || !super.canUse()) {
            return false;
        }

        return this.target == null || this.threatSensor.isEffectivelyEngageable(this.target);
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getStance() == CombatStance.AGGRESSIVE && super.canContinueToUse();
    }
}
