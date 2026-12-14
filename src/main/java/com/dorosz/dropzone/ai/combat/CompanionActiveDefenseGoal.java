package com.dorosz.dropzone.ai.combat;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;

public class CompanionActiveDefenseGoal extends Goal {

    private static final double SCAN_RADIUS = 6.0D;

    private final CompanionEntity companion;
    private final CompanionKitingGoal kitingGoal;
    private final CompanionThreatSensor threatSensor;

    public CompanionActiveDefenseGoal(CompanionEntity companion, CompanionKitingGoal kitingGoal) {
        this.companion = companion;
        this.kitingGoal = kitingGoal;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    @Override
    public boolean canUse() {
        if (this.companion.getTarget() == null || this.anotherGoalOwnsTheStrikes() || !this.canWieldMelee()
                || !this.companion.isAttackReady() || this.companion.isHoldingGuard()) {
            return false;
        }
        Monster nearest = this.findNearestAdjacentChaser();
        if (nearest != null) {
            this.companion.doHurtTarget(nearest);
            this.companion.debugCombatLog("activeDefense attack: target={} primary={}", nearest, this.companion.getTarget());
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {

        return false;
    }

    @Nullable
    private Monster findNearestAdjacentChaser() {
        LivingEntity primary = this.companion.getTarget();
        Monster nearest = null;
        double nearestDistanceSqr = Double.MAX_VALUE;
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(SCAN_RADIUS)) {
            Monster hostile = reading.hostile();
            if (hostile == primary
                    || hostile.getTarget() != this.companion
                    || !reading.hasLineOfSight()
                    || !this.companion.isWithinMeleeAttackRange(hostile)) {
                continue;
            }
            if (reading.distanceSqr() < nearestDistanceSqr) {
                nearestDistanceSqr = reading.distanceSqr();
                nearest = hostile;
            }
        }
        return nearest;
    }

    private boolean anotherGoalOwnsTheStrikes() {
        return this.kitingGoal.isActive() || this.companion.fightsAsCaster() || this.companion.isFightingLastStand();
    }

    private boolean canWieldMelee() {
        return !this.companion.getProfile().fightsFromRange()
                && !CompanionEntity.isRangedWeapon(this.companion.getItemBySlot(EquipmentSlot.MAINHAND));
    }
}
