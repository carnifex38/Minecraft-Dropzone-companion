package com.dorosz.dropzone.ai.combat;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.InteractionHand;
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
        if (this.companion.getTarget() == null || this.companion.isAggressive() || !this.canWieldMelee() || !this.companion.isAttackReady()) {
            return false;
        }
        Monster nearest = this.findNearestAdjacentChaser();
        if (nearest != null) {
            this.companion.swing(InteractionHand.MAIN_HAND);
            this.companion.doHurtTarget(nearest);
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] activeDefense attack: target={} primary={}", nearest, this.companion.getTarget());
            }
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

    private boolean canWieldMelee() {
        return this.companion.getProfile() != CombatProfile.RANGED
                && !CompanionEntity.isRangedWeapon(this.companion.getItemBySlot(EquipmentSlot.MAINHAND));
    }
}
