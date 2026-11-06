package com.dorosz.dropzone.ai.combat;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;

public class CompanionActiveDefenseGoal extends Goal {

    private static final double SCAN_RADIUS = 6.0D;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    public CompanionActiveDefenseGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    @Override
    public boolean canUse() {
        if (this.companion.getTarget() == null || this.companion.isAggressive() || !this.canWieldMelee()
                || !this.companion.isAttackReady() || this.companion.isHoldingGuard()) {
            return false;
        }
        Monster nearest = this.findNearestStrikeableThreat();
        if (nearest != null) {
            this.companion.doHurtTarget(nearest);
            this.companion.debugCombatLog("activeDefense attack: target={} primary={} seated={}",
                    nearest, this.companion.getTarget(), this.companion.isOrderedToSit());
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {

        return false;
    }

    @Nullable
    private Monster findNearestStrikeableThreat() {
        LivingEntity primary = this.companion.getTarget();
        boolean primaryLeftToMeleeGoal = !this.companion.isOrderedToSit();
        Monster nearest = null;
        double nearestDistanceSqr = Double.MAX_VALUE;
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(SCAN_RADIUS)) {
            Monster hostile = reading.hostile();
            boolean eligible = hostile == primary ? !primaryLeftToMeleeGoal : hostile.getTarget() == this.companion;
            if (!eligible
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

    private boolean canWieldMelee() {
        return this.companion.getProfile() != CombatProfile.RANGED
                && !CompanionEntity.isRangedWeapon(this.companion.getItemBySlot(EquipmentSlot.MAINHAND));
    }
}
