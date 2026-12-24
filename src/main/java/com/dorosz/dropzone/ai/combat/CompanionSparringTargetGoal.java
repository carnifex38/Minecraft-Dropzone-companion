package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity;
import com.dorosz.dropzone.sparring.SparringEngagement;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionSparringTargetGoal extends Goal {
    private final CompanionEntity companion;

    public CompanionSparringTargetGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        return this.companion.sparring().isFighting();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.sparring().isFighting();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.keepAnOpponentAsTheTarget();
    }

    @Override
    public void tick() {
        this.keepAnOpponentAsTheTarget();
    }

    @Override
    public void stop() {
        if (this.companion.getTarget() instanceof CompanionEntity) {
            this.companion.setTarget(null);
        }
    }

    private void keepAnOpponentAsTheTarget() {
        LivingEntity target = this.companion.getTarget();
        if (target != null && target.isAlive() && SparringEngagement.areOpponents(this.companion, target)) {
            return;
        }
        this.companion.setTarget(SparringBellBlockEntity.nearestOpponentOf(this.companion).orElse(null));
    }
}
