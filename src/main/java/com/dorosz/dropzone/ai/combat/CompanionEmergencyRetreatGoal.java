package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.ai.work.TickThrottle;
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

    public static final int FLEE_RETRY_INTERVAL_TICKS = 5;
    public static final int FLEE_DEADLINE_TICKS = 40;
    public static final int MAX_HEAL_RETREATS = 2;

    private static final int STUCK_CHECK_INTERVAL_TICKS = 10;

    private static final double STUCK_MIN_PROGRESS_SQR = 0.25D;

    private static final double LAST_STAND_SCAN_RADIUS = 6.0D;

    private final CompanionEntity companion;
    private final CompanionHealingConsumption consumption;
    private final CompanionThreatSensor threatSensor;
    private final TickThrottle fleeThrottle;

    private boolean healStarted;

    private boolean fleeMoveSucceeded;

    private boolean fleeAbandoned;

    private long fleeDeadlineTick;
    private int healRetreats;
    private long fleeSamplesPerformed;

    private long lastStuckCheckTick;
    private Vec3 lastStuckCheckPos;

    public CompanionEmergencyRetreatGoal(CompanionEntity companion) {
        this.companion = companion;
        this.consumption = new CompanionHealingConsumption(companion);
        this.threatSensor = new CompanionThreatSensor(companion);
        this.fleeThrottle = new TickThrottle(companion.getId() % FLEE_RETRY_INTERVAL_TICKS);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    public long fleeSamplesPerformed() {
        return this.fleeSamplesPerformed;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getStance() == CombatStance.PASSIVE
                || this.companion.getHealth() >= this.companion.getMaxHealth() * HEALTH_THRESHOLD_FRACTION) {
            return false;
        }
        LivingEntity target = this.companion.getTarget();
        if (target == null && !DebugSettings.isCombatDebugEnabled()) {
            return false;
        }
        int nearbyHostiles = this.countNearbyHostiles();
        this.companion.debugCombatLog(
                "emergencyRetreat check: health={}/{} target={} nearbyHostiles={}",
                this.companion.getHealth(), this.companion.getMaxHealth(), target, nearbyHostiles
        );
        return target != null && nearbyHostiles >= MIN_HOSTILE_COUNT;
    }

    @Override
    public void start() {
        this.healStarted = false;
        this.fleeMoveSucceeded = false;
        this.fleeAbandoned = false;
        this.healRetreats = 0;
        this.fleeDeadlineTick = this.companion.level().getGameTime() + FLEE_DEADLINE_TICKS;
        this.tryFleeIfDue();
    }

    private void tryFleeIfDue() {
        long now = this.companion.level().getGameTime();
        if (now >= this.fleeDeadlineTick) {
            this.markTrapped();
            this.companion.debugCombatLog(
                    "emergencyRetreat: no flee could be started within {} ticks - healing in place", FLEE_DEADLINE_TICKS
            );
            return;
        }
        if (!this.canPathNow() || !this.fleeThrottle.ready(now, FLEE_RETRY_INTERVAL_TICKS)) {
            return;
        }
        this.attemptFlee();
    }

    private void attemptFlee() {
        this.fleeSamplesPerformed++;
        Vec3 fleeTarget = this.threatSensor.findEscapeDestination(FLEE_SEARCH_RADIUS, FLEE_SEARCH_VERTICAL);
        if (fleeTarget == null) {

            this.markTrapped();
            this.companion.debugCombatLog("emergencyRetreat attemptFlee: fleeTarget=null - no viable escape, healing in place");
            return;
        }
        boolean moveStarted = this.companion.getNavigation().moveTo(fleeTarget.x, fleeTarget.y, fleeTarget.z, FLEE_SPEED_MODIFIER);
        this.companion.debugCombatLog(
                "emergencyRetreat attemptFlee: fleeTarget={} moveStarted={} distanceToFleeTarget={}",
                fleeTarget, moveStarted, Math.sqrt(this.companion.position().distanceToSqr(fleeTarget))
        );
        if (moveStarted) {
            this.fleeMoveSucceeded = true;
            this.lastStuckCheckTick = this.companion.level().getGameTime();
            this.lastStuckCheckPos = this.companion.position();

            this.companion.setSprinting(true);
        }
    }

    private boolean canPathNow() {
        return !(this.companion.getNavigation() instanceof CompanionPathNavigation navigation) || navigation.canPathNow();
    }

    @Override
    public void tick() {

        if (this.fleeAbandoned) {
            this.tickLastStandDefense();
        }
        if (!this.healStarted) {
            if (!this.fleeMoveSucceeded && !this.fleeAbandoned) {

                this.tryFleeIfDue();
                return;
            }
            if (this.fleeMoveSucceeded && !this.fleeAbandoned && !this.companion.getNavigation().isDone()) {

                long time = this.companion.level().getGameTime();
                if (time - this.lastStuckCheckTick >= STUCK_CHECK_INTERVAL_TICKS) {
                    Vec3 currentPos = this.companion.position();
                    if (currentPos.distanceToSqr(this.lastStuckCheckPos) < STUCK_MIN_PROGRESS_SQR) {
                        this.markTrapped();
                        this.companion.debugCombatLog(
                                "emergencyRetreat: stuck mid-flee (moved less than {} blocks in {} ticks) - abandoning, healing in place",
                                Math.sqrt(STUCK_MIN_PROGRESS_SQR), STUCK_CHECK_INTERVAL_TICKS
                        );
                    }
                    this.lastStuckCheckTick = time;
                    this.lastStuckCheckPos = currentPos;
                }
            }
            if (this.fleeAbandoned || this.companion.getNavigation().isDone()) {

                this.companion.setSprinting(false);
                this.companion.debugCombatLog(
                        "emergencyRetreat: navigation done, starting heal (health={}/{}, stillHaveTarget={})",
                        this.companion.getHealth(), this.companion.getMaxHealth(), this.companion.getTarget() != null
                );
                this.consumption.tryStart();
                this.healStarted = true;
            }
        } else {
            this.consumption.tick();

            if (this.canRetreatFurtherWhileHealing()) {
                this.healRetreats++;
                this.fleeSamplesPerformed++;
                Vec3 fleeTarget = this.threatSensor.findEscapeDestination(FLEE_SEARCH_RADIUS, FLEE_SEARCH_VERTICAL);
                if (fleeTarget != null) {
                    this.companion.getNavigation().moveTo(fleeTarget.x, fleeTarget.y, fleeTarget.z, HEAL_RETREAT_SPEED_MODIFIER);
                }
            }
        }
    }

    private boolean canRetreatFurtherWhileHealing() {
        return this.consumption.isActive()
                && this.fleeMoveSucceeded
                && !this.fleeAbandoned
                && this.healRetreats < MAX_HEAL_RETREATS
                && this.companion.getNavigation().isDone()
                && this.canPathNow()
                && this.fleeThrottle.ready(this.companion.level().getGameTime(), FLEE_RETRY_INTERVAL_TICKS);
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
        this.companion.debugCombatLog(
                "lastStand attack: target={} health={} primary={}",
                weakest, weakestHealth, primary
        );
    }
}
