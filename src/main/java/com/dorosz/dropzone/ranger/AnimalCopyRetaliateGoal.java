package com.dorosz.dropzone.ranger;

import java.util.EnumSet;
import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

final class AnimalCopyRetaliateGoal extends Goal {
    private final Mob copy;
    private final UUID companionId;
    private LivingEntity attacker;

    AnimalCopyRetaliateGoal(Mob copy, UUID companionId) {
        this.copy = copy;
        this.companionId = companionId;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        CompanionEntity companion = AnimalCopyKeeper.findCompanion(this.copy, this.companionId);
        return companion != null
                && AnimalCopyRules.mayFight(companion)
                && AnimalCopyRules.mayChooseItself(this.copy, companion, this.copy.getLastHurtByMob());
    }

    @Override
    public boolean canContinueToUse() {
        CompanionEntity companion = AnimalCopyKeeper.findCompanion(this.copy, this.companionId);
        return companion != null
                && this.attacker != null
                && AnimalCopyRules.mayFight(companion)
                && AnimalCopyRules.withinLeash(this.copy, companion)
                && AnimalCopyRules.mayAttack(this.copy, companion, this.attacker);
    }

    @Override
    public void start() {
        this.attacker = this.copy.getLastHurtByMob();
        this.copy.setTarget(this.attacker);
    }

    @Override
    public void stop() {
        if (this.attacker != null && this.copy.getTarget() == this.attacker) {
            this.copy.setTarget(null);
        }
        this.attacker = null;
    }
}
