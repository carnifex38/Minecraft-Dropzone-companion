package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.LowHealthResponse;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public class CompanionEmergencyRetreatGoal extends Goal {
    private enum Phase {
        FLEEING,
        RECOVERING
    }

    public static final float RE_ENGAGE_HEALTH_FRACTION = 0.5F;
    public static final float RETREAT_DAMAGE_FRACTION = 0.5F;
    private static final double THREAT_SCAN_RADIUS = 10.0D;
    private static final int MIN_HOSTILE_COUNT = 2;

    private static final int FLEE_SEARCH_RADIUS = 16;
    private static final int FLEE_SEARCH_VERTICAL = 8;
    private static final double FLEE_SPEED_MODIFIER = 1.2D;

    public static final int FLEE_RETRY_INTERVAL_TICKS = 5;
    public static final int FLEE_DEADLINE_TICKS = 40;
    public static final int MAX_HEAL_RETREATS = 2;
    public static final int REFLEE_INTERVAL_TICKS = 20;
    public static final double REFLEE_TRIGGER_DISTANCE = 6.0D;
    public static final int RETREAT_COOLDOWN_TICKS = 100;
    private static final int HOSTILE_PRESENCE_CHECK_TICKS = 10;

    private static final int STUCK_CHECK_INTERVAL_TICKS = 10;
    private static final double STUCK_MIN_PROGRESS_SQR = 0.25D;
    private static final double LAST_STAND_SCAN_RADIUS = 6.0D;

    private final CompanionEntity companion;
    private final CompanionHealingConsumption consumption;
    private final CompanionThreatSensor threatSensor;
    private final TickThrottle fleeThrottle;
    private final TickThrottle refleeThrottle;
    private final TickThrottle hostilePresenceThrottle;

    private Phase phase = Phase.FLEEING;
    private boolean fleeMoveSucceeded;
    private boolean trapped;
    private boolean trappedWithoutHealing;
    private boolean hostilesNearby;
    private boolean hostilePressing;
    private int refleesUsed;
    private long fleeDeadlineTick;
    private long cooldownUntilTick = Long.MIN_VALUE;
    private long fleeSamplesPerformed;
    private long retreatsStarted;

    private long lastStuckCheckTick;
    private Vec3 lastStuckCheckPos;

    public CompanionEmergencyRetreatGoal(CompanionEntity companion) {
        this.companion = companion;
        this.consumption = new CompanionHealingConsumption(companion);
        this.threatSensor = new CompanionThreatSensor(companion);
        this.fleeThrottle = new TickThrottle(companion.getId() % FLEE_RETRY_INTERVAL_TICKS);
        this.refleeThrottle = new TickThrottle(companion.getId() % REFLEE_INTERVAL_TICKS);
        this.hostilePresenceThrottle = new TickThrottle(companion.getId() % HOSTILE_PRESENCE_CHECK_TICKS);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    public long fleeSamplesPerformed() {
        return this.fleeSamplesPerformed;
    }

    public long retreatsStarted() {
        return this.retreatsStarted;
    }

    @Override
    public boolean canUse() {
        LowHealthResponse response = this.companion.getLowHealthResponse();
        if (this.companion.getStance() == CombatStance.PASSIVE
                || this.companion.sparring().isFighting()
                || response == LowHealthResponse.STAND_GROUND
                || !this.companion.isBelowRetreatHealth()
                || this.companion.level().getGameTime() < this.cooldownUntilTick) {
            return false;
        }
        if (response == LowHealthResponse.RETREAT_TO_HEAL && !this.companion.hasHealingItemInHotbar()) {
            return false;
        }
        LivingEntity target = this.companion.getTarget();
        if (target == null && !DebugSettings.isCombatDebugEnabled()) {
            return false;
        }
        int nearbyHostiles = this.countNearbyHostiles();
        this.companion.debugCombatLog(
                "emergencyRetreat check: health={}/{} target={} nearbyHostiles={} response={}",
                this.companion.getHealth(), this.companion.getMaxHealth(), target, nearbyHostiles, response
        );
        return target != null && nearbyHostiles >= MIN_HOSTILE_COUNT;
    }

    @Override
    public void start() {
        this.retreatsStarted++;
        this.companion.setEmergencyRetreating(true);
        this.phase = Phase.FLEEING;
        this.fleeMoveSucceeded = false;
        this.trapped = false;
        this.companion.setFightingLastStand(false);
        this.trappedWithoutHealing = false;
        this.hostilesNearby = true;
        this.hostilePressing = false;
        this.refleesUsed = 0;
        this.fleeDeadlineTick = this.companion.level().getGameTime() + FLEE_DEADLINE_TICKS;
        this.tryFleeIfDue();
    }

    private void tryFleeIfDue() {
        long now = this.companion.level().getGameTime();
        if (now >= this.fleeDeadlineTick) {
            this.markTrapped();
            this.companion.debugCombatLog(
                    "emergencyRetreat: no flee could be started within {} ticks - recovering in place", FLEE_DEADLINE_TICKS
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
            this.companion.debugCombatLog("emergencyRetreat attemptFlee: fleeTarget=null - no viable escape, recovering in place");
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
        if (this.phase == Phase.FLEEING) {
            this.tickFleeing();
        } else {
            this.tickRecovering();
        }
    }

    private void tickFleeing() {
        if (!this.trapped && !this.fleeMoveSucceeded) {
            this.tryFleeIfDue();
            if (!this.trapped) {
                return;
            }
        }
        if (!this.trapped && !this.companion.getNavigation().isDone()) {
            this.checkStuckMidFlee();
            if (!this.trapped) {
                return;
            }
        }
        this.beginRecovery();
    }

    private void checkStuckMidFlee() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastStuckCheckTick < STUCK_CHECK_INTERVAL_TICKS) {
            return;
        }
        Vec3 currentPos = this.companion.position();
        if (currentPos.distanceToSqr(this.lastStuckCheckPos) < STUCK_MIN_PROGRESS_SQR) {
            this.markTrapped();
            this.companion.debugCombatLog(
                    "emergencyRetreat: stuck mid-flee (moved less than {} blocks in {} ticks) - recovering in place",
                    Math.sqrt(STUCK_MIN_PROGRESS_SQR), STUCK_CHECK_INTERVAL_TICKS
            );
        }
        this.lastStuckCheckTick = time;
        this.lastStuckCheckPos = currentPos;
    }

    private void beginRecovery() {
        this.phase = Phase.RECOVERING;
        this.companion.setSprinting(false);
        if (this.trapped) {
            this.companion.getNavigation().stop();
        }
        this.refreshHostilePresence();
        boolean healing = this.tryStartHealing();
        if (this.trapped && !healing) {
            this.trappedWithoutHealing = true;
            this.companion.debugCombatLog("emergencyRetreat: trapped with nothing to heal with - standing down to fight");
            return;
        }
        this.companion.debugCombatLog(
                "emergencyRetreat: recovering (health={}/{}, healing={}, wellFed={}, trapped={}, hostilesNearby={})",
                this.companion.getHealth(), this.companion.getMaxHealth(), healing, this.companion.isWellFed(),
                this.trapped, this.hostilesNearby
        );
    }

    private void tickRecovering() {
        if (this.trapped) {
            this.tickLastStandDefense();
        }
        this.consumption.tick();
        if (!this.consumption.isActive()) {
            this.tryStartHealing();
        }
        long now = this.companion.level().getGameTime();
        if (this.hostilePresenceThrottle.ready(now, HOSTILE_PRESENCE_CHECK_TICKS)) {
            this.refreshHostilePresence();
        }
        if (this.companion.isSprinting() && this.companion.getNavigation().isDone()) {
            this.companion.setSprinting(false);
        }
        if (this.canRefleeNow(now)) {
            this.refleesUsed++;
            this.attemptFlee();
        }
    }

    private boolean canRefleeNow(long now) {
        return !this.trapped
                && this.hostilePressing
                && this.refleesUsed < MAX_HEAL_RETREATS
                && this.companion.getNavigation().isDone()
                && this.canPathNow()
                && this.refleeThrottle.ready(now, REFLEE_INTERVAL_TICKS);
    }

    private boolean tryStartHealing() {
        if (this.consumption.isActive()) {
            return true;
        }
        int slot = this.companion.findBestHealingItemSlot();
        if (slot < 0) {
            return false;
        }
        ItemStack item = this.companion.getInventory().getItem(slot);
        if (item.getFoodProperties(this.companion) != null && this.companion.isWellFed()) {
            return false;
        }
        return this.consumption.tryStart();
    }

    private void refreshHostilePresence() {
        double nearestDistanceSqr = Double.MAX_VALUE;
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(THREAT_SCAN_RADIUS)) {
            nearestDistanceSqr = Math.min(nearestDistanceSqr, reading.distanceSqr());
        }
        this.hostilesNearby = nearestDistanceSqr != Double.MAX_VALUE;
        this.hostilePressing = nearestDistanceSqr <= REFLEE_TRIGGER_DISTANCE * REFLEE_TRIGGER_DISTANCE;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.companion.getStance() == CombatStance.PASSIVE || this.trappedWithoutHealing || this.companion.sparring().isFighting()) {
            return false;
        }
        return this.phase == Phase.FLEEING || this.canKeepRecovering();
    }

    private boolean canKeepRecovering() {
        if (this.companion.getHealth() >= this.companion.getMaxHealth() * RE_ENGAGE_HEALTH_FRACTION) {
            return false;
        }
        if (this.consumption.isActive()) {
            return true;
        }
        if (this.trapped) {
            return false;
        }
        if (this.hostilePressing && this.refleesUsed >= MAX_HEAL_RETREATS) {
            return false;
        }
        if (this.companion.isWellFed() || this.companion.hasHealingItemInHotbar()) {
            return true;
        }
        return this.companion.getLowHealthResponse() == LowHealthResponse.ALWAYS_RETREAT && this.hostilesNearby;
    }

    @Override
    public void stop() {
        this.companion.setEmergencyRetreating(false);
        this.companion.setFightingLastStand(false);
        this.consumption.cancel();
        this.companion.setSprinting(false);
        this.companion.setAggressive(false);
        this.cooldownUntilTick = this.companion.level().getGameTime() + RETREAT_COOLDOWN_TICKS;
        this.companion.debugCombatLog(
                "emergencyRetreat: ending (health={}/{}, phase={}, trapped={}) - no new retreat for {} ticks",
                this.companion.getHealth(), this.companion.getMaxHealth(), this.phase, this.trapped, RETREAT_COOLDOWN_TICKS
        );
    }

    private int countNearbyHostiles() {
        return this.threatSensor.scanThreats(THREAT_SCAN_RADIUS).size();
    }

    private void markTrapped() {
        this.trapped = true;
        this.companion.setFightingLastStand(true);
        this.companion.setAggressive(true);
    }

    private void tickLastStandDefense() {
        if (!this.companion.isAttackReady() || this.companion.isHoldingGuard()) {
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
        this.companion.doHurtTarget(weakest);
        this.companion.debugCombatLog(
                "lastStand attack: target={} health={} primary={}",
                weakest, weakestHealth, primary
        );
    }
}
