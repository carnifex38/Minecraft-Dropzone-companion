package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.Vec3;

public class CompanionEmergencyRetreatGoal extends Goal {

    private static final float HEALTH_THRESHOLD_FRACTION = 0.35F;
    private static final double THREAT_SCAN_RADIUS = 10.0D;
    private static final int MIN_HOSTILE_COUNT = 2;

    private static final int FLEE_SEARCH_RADIUS = 16;
    private static final int FLEE_SEARCH_VERTICAL = 8;
    private static final double FLEE_SPEED_MODIFIER = 1.2D;

    private static final double HEAL_RETREAT_SPEED_MODIFIER = 0.6D;

    private final CompanionEntity companion;
    private final CompanionHealingConsumption consumption;
    private final CompanionThreatSensor threatSensor;

    private boolean healStarted;

    private boolean fleeMoveSucceeded;

    private boolean fleeAbandoned;

    private static final int MAX_FLEE_ATTEMPTS = 20;
    private int fleeAttemptTicks;

    private static final int STUCK_CHECK_INTERVAL_TICKS = 10;

    private static final double STUCK_MIN_PROGRESS_SQR = 0.25D;
    private long lastStuckCheckTick;
    private Vec3 lastStuckCheckPos;

    private static final double LAST_STAND_SCAN_RADIUS = 6.0D;

    public CompanionEmergencyRetreatGoal(CompanionEntity companion) {
        this.companion = companion;
        this.consumption = new CompanionHealingConsumption(companion);
        this.threatSensor = new CompanionThreatSensor(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.companion.getStance() == CombatStance.PASSIVE
                || this.companion.getHealth() >= this.companion.getMaxHealth() * HEALTH_THRESHOLD_FRACTION) {
            return false;
        }
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] emergencyRetreat check: health={}/{} target={} nearbyHostiles={}",
                    this.companion.getHealth(), this.companion.getMaxHealth(),
                    this.companion.getTarget(), this.countNearbyHostiles()
            );
        }

        if (this.companion.getTarget() == null) {
            return false;
        }
        return this.countNearbyHostiles() >= MIN_HOSTILE_COUNT;
    }

    @Override
    public void start() {
        this.healStarted = false;
        this.fleeMoveSucceeded = false;
        this.fleeAbandoned = false;
        this.fleeAttemptTicks = 0;
        this.attemptFlee();
    }

    private void attemptFlee() {
        Vec3 fleeTarget = this.threatSensor.findEscapeDestination(FLEE_SEARCH_RADIUS, FLEE_SEARCH_VERTICAL);
        if (fleeTarget == null) {

            this.markTrapped();
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] emergencyRetreat attemptFlee: fleeTarget=null - no viable escape, healing in place");
            }
            return;
        }
        boolean moveStarted = this.companion.getNavigation().moveTo(fleeTarget.x, fleeTarget.y, fleeTarget.z, FLEE_SPEED_MODIFIER);
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] emergencyRetreat attemptFlee: fleeTarget={} moveStarted={} attempt={} distanceToFleeTarget={}",
                    fleeTarget, moveStarted, this.fleeAttemptTicks,
                    Math.sqrt(this.companion.position().distanceToSqr(fleeTarget))
            );
        }
        if (moveStarted) {
            this.fleeMoveSucceeded = true;
            this.lastStuckCheckTick = this.companion.level().getGameTime();
            this.lastStuckCheckPos = this.companion.position();

            this.companion.setSprinting(true);
        } else {
            this.fleeAttemptTicks++;
            if (this.fleeAttemptTicks >= MAX_FLEE_ATTEMPTS) {

                this.markTrapped();
            }
        }
    }

    @Override
    public void tick() {

        if (this.fleeAbandoned) {
            this.tickLastStandDefense();
        }
        if (!this.healStarted) {
            if (!this.fleeMoveSucceeded && !this.fleeAbandoned) {

                this.attemptFlee();
                return;
            }
            if (this.fleeMoveSucceeded && !this.fleeAbandoned && !this.companion.getNavigation().isDone()) {

                long time = this.companion.level().getGameTime();
                if (time - this.lastStuckCheckTick >= STUCK_CHECK_INTERVAL_TICKS) {
                    Vec3 currentPos = this.companion.position();
                    if (currentPos.distanceToSqr(this.lastStuckCheckPos) < STUCK_MIN_PROGRESS_SQR) {
                        this.markTrapped();
                        if (DebugSettings.isCombatDebugEnabled()) {
                            Dropzone.LOGGER.info(
                                    "[dropzone] emergencyRetreat: stuck mid-flee (moved less than {} blocks in {} ticks) - abandoning, healing in place",
                                    Math.sqrt(STUCK_MIN_PROGRESS_SQR), STUCK_CHECK_INTERVAL_TICKS
                            );
                        }
                    }
                    this.lastStuckCheckTick = time;
                    this.lastStuckCheckPos = currentPos;
                }
            }
            if (this.fleeAbandoned || this.companion.getNavigation().isDone()) {

                this.companion.setSprinting(false);
                if (DebugSettings.isCombatDebugEnabled()) {
                    Dropzone.LOGGER.info(
                            "[dropzone] emergencyRetreat: navigation done, starting heal (health={}/{}, stillHaveTarget={})",
                            this.companion.getHealth(), this.companion.getMaxHealth(), this.companion.getTarget() != null
                    );
                }
                this.consumption.tryStart();
                this.healStarted = true;
            }
        } else {
            this.consumption.tick();

            if (this.consumption.isActive() && this.companion.getNavigation().isDone()) {
                Vec3 fleeTarget = this.threatSensor.findEscapeDestination(FLEE_SEARCH_RADIUS, FLEE_SEARCH_VERTICAL);
                if (fleeTarget != null) {
                    this.companion.getNavigation().moveTo(fleeTarget.x, fleeTarget.y, fleeTarget.z, HEAL_RETREAT_SPEED_MODIFIER);
                }
            }
        }
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getStance() != CombatStance.PASSIVE
                && (!this.healStarted || this.consumption.isActive());
    }

    @Override
    public void stop() {

        this.consumption.cancel();

        this.companion.setSprinting(false);

        this.companion.setAggressive(false);
    }

    private int countNearbyHostiles() {
        return this.threatSensor.scanThreats(THREAT_SCAN_RADIUS).size();
    }

    private void markTrapped() {
        this.fleeAbandoned = true;
        this.companion.setAggressive(true);
    }

    private void tickLastStandDefense() {
        if (!this.companion.isAttackReady()) {
            return;
        }
        LivingEntity primary = this.companion.getTarget();
        Monster weakest = null;
        double weakestHealth = Double.MAX_VALUE;
        double weakestDistanceSqr = Double.MAX_VALUE;
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(LAST_STAND_SCAN_RADIUS)) {
            Monster hostile = reading.hostile();
            if (hostile.getTarget() != this.companion || !reading.hasLineOfSight() || !this.companion.isWithinMeleeAttackRange(hostile)) {
                continue;
            }
            double health = hostile.getHealth();
            if (health < weakestHealth || (health == weakestHealth && reading.distanceSqr() < weakestDistanceSqr)) {
                weakest = hostile;
                weakestHealth = health;
                weakestDistanceSqr = reading.distanceSqr();
            }
        }
        if (weakest == null) {
            return;
        }
        this.companion.swing(InteractionHand.MAIN_HAND);
        this.companion.doHurtTarget(weakest);
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] lastStand attack: target={} health={} primary={}",
                    weakest, weakestHealth, primary
            );
        }
    }
}
