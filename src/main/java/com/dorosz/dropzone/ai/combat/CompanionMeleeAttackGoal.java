package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

public class CompanionMeleeAttackGoal extends MeleeAttackGoal {
    private static final long TICKS_BETWEEN_WALKING_ON_AFTER_AN_ATTACK = 10L;

    private final CompanionEntity companion;
    private final double speedTowardsTheTarget;
    private final TickThrottle walkingOnThrottle = new TickThrottle();

    public CompanionMeleeAttackGoal(CompanionEntity companion, double speedModifier, boolean followingTargetEvenIfNotSeen) {
        super(companion, speedModifier, followingTargetEvenIfNotSeen);
        this.companion = companion;
        this.speedTowardsTheTarget = speedModifier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.canWieldMelee() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.canWieldMelee() && super.canContinueToUse();
    }

    @Override
    protected boolean canPerformAttack(LivingEntity target) {
        boolean bridged = CompanionCombat.integration().isPresent() && this.companion.wieldsMeleeWeapon();
        boolean swingReady = bridged
                ? this.companion.isAttackReady() && !this.companion.isHoldingGuard()
                : this.isTimeToAttack();
        return swingReady
                && (!bridged || target.isAlive())
                && this.companion.isWithinMeleeAttackRange(target)
                && this.companion.canSeeToStrike(target);
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (this.canPerformAttack(target)) {
            this.resetAttackCooldown();
            this.companion.doHurtTarget(target);
            return;
        }
        if (this.mayStartAnAnimatedAttackFromBeyondAPlainBlow(target) && this.companion.beginAnAnimatedAttackOrNothing(target)) {
            return;
        }
        this.walkOnWhenAnAnimatedAttackLeftTheCompanionStanding(target);
    }

    private void walkOnWhenAnAnimatedAttackLeftTheCompanionStanding(LivingEntity target) {
        if (!this.companion.leavesTheReachBeyondAPlainBlowToAnimatedAttacks()
                || !this.companion.getNavigation().isDone()
                || !target.isAlive()
                || this.companion.isWithinMeleeAttackRange(target)
                || CompanionCombat.integration().isHeldByItsAnimatedAttack(this.companion)
                || !this.walkingOnThrottle.ready(this.companion.level().getGameTime(), TICKS_BETWEEN_WALKING_ON_AFTER_AN_ATTACK)) {
            return;
        }
        this.companion.getNavigation().moveTo(target, this.speedTowardsTheTarget);
    }

    private boolean mayStartAnAnimatedAttackFromBeyondAPlainBlow(LivingEntity target) {
        if (!this.companion.wieldsMeleeWeapon()
                || !this.companion.isAttackReady()
                || this.companion.isHoldingGuard()
                || !target.isAlive()
                || BodyParts.isMadeOfParts(target)) {
            return false;
        }
        double start = CompanionCombat.integration().distanceAnimatedAttacksMayStartFrom(this.companion);
        return start > 0.0D
                && this.companion.distanceToSqr(target) <= start * start
                && this.companion.canSeeToStrike(target);
    }

    private boolean canWieldMelee() {
        return !this.companion.getProfile().fightsFromRange()
                && !this.companion.fightsAsCaster()
                && !CompanionEntity.isRangedWeapon(this.companion.getItemBySlot(EquipmentSlot.MAINHAND));
    }
}
