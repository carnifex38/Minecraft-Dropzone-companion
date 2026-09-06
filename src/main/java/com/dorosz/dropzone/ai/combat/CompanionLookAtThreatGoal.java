package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionLookAtThreatGoal extends Goal {
    private final CompanionEntity companion;

    public CompanionLookAtThreatGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.companion.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public void tick() {
        LivingEntity target = this.companion.getTarget();
        if (target != null) {
            this.companion.getLookControl().setLookAt(target.getX(), target.getEyeY(), target.getZ());
        }
    }
}
