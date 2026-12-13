package com.dorosz.dropzone.ranger;

import java.util.EnumSet;
import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

final class AnimalCopyAssistGoal extends Goal {
    private final Mob copy;
    private final UUID companionId;
    private LivingEntity assisted;

    AnimalCopyAssistGoal(Mob copy, UUID companionId) {
        this.copy = copy;
        this.companionId = companionId;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        CompanionEntity companion = AnimalCopyKeeper.findCompanion(this.copy, this.companionId);
        return companion != null && AnimalCopyRules.mayFight(companion) && AnimalCopyRules.mayAttack(this.copy, companion, companion.getTarget());
    }

    @Override
    public boolean canContinueToUse() {
        CompanionEntity companion = AnimalCopyKeeper.findCompanion(this.copy, this.companionId);
        return companion != null
                && this.assisted != null
                && companion.getTarget() == this.assisted
                && AnimalCopyRules.mayFight(companion)
                && AnimalCopyRules.withinLeash(this.copy, companion)
                && AnimalCopyRules.mayAttack(this.copy, companion, this.assisted);
    }

    @Override
    public void start() {
        CompanionEntity companion = AnimalCopyKeeper.findCompanion(this.copy, this.companionId);
        this.assisted = companion == null ? null : companion.getTarget();
        this.copy.setTarget(this.assisted);
    }

    @Override
    public void stop() {
        if (this.assisted != null && this.copy.getTarget() == this.assisted) {
            this.copy.setTarget(null);
        }
        this.assisted = null;
    }
}
