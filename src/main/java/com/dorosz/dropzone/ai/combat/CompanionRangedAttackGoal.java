package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;

public class CompanionRangedAttackGoal extends RangedBowAttackGoal<CompanionEntity> {

    public static final float ATTACK_RADIUS = 50.0F;

    private final CompanionEntity companion;

    public CompanionRangedAttackGoal(CompanionEntity companion) {
        super(companion, 1.0D, 20, ATTACK_RADIUS);
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.companion.getProfile() != CombatProfile.MELEE && !this.companion.fightsAsCaster() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getProfile() != CombatProfile.MELEE && !this.companion.fightsAsCaster() && super.canContinueToUse();
    }
}
