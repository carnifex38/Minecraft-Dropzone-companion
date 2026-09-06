package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

public class TargetCompanionGoal extends NearestAttackableTargetGoal<CompanionEntity> {
    public TargetCompanionGoal(Mob mob) {
        super(mob, CompanionEntity.class, true);
    }
}
