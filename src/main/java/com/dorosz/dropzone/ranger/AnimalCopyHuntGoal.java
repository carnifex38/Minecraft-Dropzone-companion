package com.dorosz.dropzone.ranger;

import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;

final class AnimalCopyHuntGoal extends NearestAttackableTargetGoal<Monster> {
    private static final int SCAN_INTERVAL_TICKS = 10;

    private final Mob copy;
    private final UUID companionId;

    AnimalCopyHuntGoal(Mob copy, UUID companionId) {
        super(copy, Monster.class, SCAN_INTERVAL_TICKS, true, false, target -> isWorthHunting(copy, companionId, target));
        this.copy = copy;
        this.companionId = companionId;
    }

    @Override
    protected double getFollowDistance() {
        return AnimalCopyRules.HUNT_RANGE;
    }

    @Override
    public boolean canUse() {
        CompanionEntity companion = AnimalCopyKeeper.findCompanion(this.copy, this.companionId);
        return companion != null && AnimalCopyRules.mayHunt(companion) && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        CompanionEntity companion = AnimalCopyKeeper.findCompanion(this.copy, this.companionId);
        return companion != null
                && AnimalCopyRules.mayHunt(companion)
                && AnimalCopyRules.withinLeash(this.copy, companion)
                && super.canContinueToUse();
    }

    private static boolean isWorthHunting(Mob copy, UUID companionId, LivingEntity target) {
        CompanionEntity companion = AnimalCopyKeeper.findCompanion(copy, companionId);
        return companion != null
                && target.distanceToSqr(companion) <= AnimalCopyRules.HUNT_RANGE * AnimalCopyRules.HUNT_RANGE
                && AnimalCopyRules.mayChooseItself(copy, companion, target);
    }
}
