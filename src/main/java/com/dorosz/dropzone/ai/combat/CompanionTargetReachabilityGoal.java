package com.dorosz.dropzone.ai.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;

public class CompanionTargetReachabilityGoal extends Goal {
    private static final long CHECK_COOLDOWN_TICKS = 20L;

    private static final int UNREACHABLE_CONFIRM_CHECKS = 3;

    private static final double CANDIDATE_SCAN_RADIUS = CompanionThreatSensor.MELEE_THREAT_RADIUS;

    private static final int MAX_REPLACEMENT_CHECKS = 8;

    private static long replacementChecksPerformed;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    private long lastCheck;
    @Nullable
    private LivingEntity streakTarget;
    private int unreachableStreak;

    public CompanionTargetReachabilityGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    public static long replacementChecksPerformed() {
        return replacementChecksPerformed;
    }

    public static void resetReplacementChecksPerformed() {
        replacementChecksPerformed = 0L;
    }

    @Override
    public boolean canUse() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastCheck < CHECK_COOLDOWN_TICKS) {
            return false;
        }

        LivingEntity target = this.companion.getTarget();
        if (target == null) {
            this.lastCheck = time;
            this.streakTarget = null;
            this.unreachableStreak = 0;
            return false;
        }

        boolean engageable = this.threatSensor.isEffectivelyEngageable(target);

        if (!engageable && !this.threatSensor.canCheckReachabilityNow()) {
            return false;
        }
        this.lastCheck = time;

        if (engageable) {
            this.streakTarget = null;
            this.unreachableStreak = 0;
            return false;
        }

        if (target != this.streakTarget) {
            this.streakTarget = target;
            this.unreachableStreak = 0;
        }
        this.unreachableStreak++;

        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] targetReachability: target={} unreachableStreak={}/{}",
                    target, this.unreachableStreak, UNREACHABLE_CONFIRM_CHECKS
            );
        }

        if (this.unreachableStreak < UNREACHABLE_CONFIRM_CHECKS) {
            return false;
        }

        this.streakTarget = null;
        this.unreachableStreak = 0;

        Monster replacement = this.findReachableReplacement(target);
        if (replacement != null) {
            this.companion.setTarget(replacement);
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] targetReachability: switching stuck target={} -> replacement={}", target, replacement);
            }
        } else {
            this.companion.setTarget(null);
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] targetReachability: giving up on stuck target={}, no reachable replacement nearby", target);
            }
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {

        return false;
    }

    @Nullable
    public Monster findReachableReplacement(LivingEntity currentTarget) {
        List<CompanionThreatSensor.ThreatReading> candidates = new ArrayList<>();
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(CANDIDATE_SCAN_RADIUS)) {
            if (reading.hostile() != currentTarget) {
                candidates.add(reading);
            }
        }
        candidates.sort(Comparator.comparingDouble(CompanionThreatSensor.ThreatReading::distanceSqr));

        int checked = 0;
        for (CompanionThreatSensor.ThreatReading reading : candidates) {
            if (checked >= MAX_REPLACEMENT_CHECKS) {
                break;
            }
            checked++;
            replacementChecksPerformed++;
            if (this.threatSensor.isEffectivelyEngageable(reading.hostile())) {
                return reading.hostile();
            }
        }
        return null;
    }
}
