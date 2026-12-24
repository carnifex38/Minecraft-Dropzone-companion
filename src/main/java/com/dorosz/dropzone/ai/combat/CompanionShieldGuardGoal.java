package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;

public class CompanionShieldGuardGoal extends Goal {

    public static final double GUARD_RADIUS = 3.5D;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    public CompanionShieldGuardGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    @Override
    public boolean canUse() {
        if (!CompanionCombat.integration().guardsWithShield()) {
            if (!CompanionCombat.integration().raisesTheShieldItself()) {
                this.companion.lowerShield();
            }
            return false;
        }
        if (!this.companion.hasShieldInOffhand()) {
            return false;
        }
        if (this.companion.isUsingItem() && !this.companion.isGuardingWithShield()) {
            return false;
        }
        boolean attackerClose = false;
        boolean attackerWindingUp = false;
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(GUARD_RADIUS)) {
            Monster hostile = reading.hostile();
            if (hostile.getTarget() != this.companion) {
                continue;
            }
            attackerClose = true;
            if (CompanionCombat.integration().isWindingUp(hostile)) {
                attackerWindingUp = true;
                break;
            }
        }
        if (!attackerClose) {
            this.companion.lowerShield();
            return false;
        }
        if (!this.companion.isGuardingWithShield()) {
            this.companion.raiseShield();
        } else if (attackerWindingUp && this.companion.ticksSinceShieldRaised() > CompanionEntity.PARRY_WINDOW_TICKS) {
            this.companion.reopenParryWindow();
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return false;
    }
}
