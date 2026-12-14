package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.CompanionSpells;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.Vec3;

public class CompanionSpellcasterGoal extends Goal {

    public static final float TIMED_CAST_PACE = 0.5F;

    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final double RETREAT_BELOW_DISTANCE = 6.0D;
    private static final double APPROACH_BEYOND_DISTANCE = 14.0D;
    private static final double OWNER_LEASH_DISTANCE = 14.0D;
    private static final double APPROACH_SPEED = 1.0D;
    private static final long HEADING_REFRESH_TICKS = 3L;
    private static final float FACING_TURN_DEGREES = 30.0F;
    private static final long APPROACH_INTERVAL_TICKS = 10L;
    private static final long CHASER_SCAN_INTERVAL_TICKS = 5L;
    private static final long CORNERED_MELEE_TICKS = 60L;
    private static final int CORNERED_TICKS_BEFORE_MELEE = 30;

    private final CompanionEntity companion;
    private final CompanionAttackCasting attackCasting;
    private final CompanionThreatSensor threatSensor;
    private long nextCheckTick;
    private long nextMoveTick;
    private long nextHeadingTick;
    private long nextChaserScanTick;
    private int corneredTicks;
    @Nullable
    private Vec3 retreatHeading;
    @Nullable
    private Monster closeChaser;

    public CompanionSpellcasterGoal(CompanionEntity companion) {
        this.companion = companion;
        this.attackCasting = new CompanionAttackCasting(companion);
        this.threatSensor = new CompanionThreatSensor(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!this.companion.fightsAsCaster()) {
            return false;
        }
        long now = this.companion.level().getGameTime();
        if (now < this.nextCheckTick) {
            return false;
        }
        this.nextCheckTick = now + CHECK_INTERVAL_TICKS;
        LivingEntity target = this.companion.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public void start() {
        this.companion.setCasterEngaged(true);
        this.companion.setAggressive(true);
        this.forgetRetreat();
        this.attackCasting.decideNextTickToo();
        this.nextMoveTick = 0L;
        this.nextHeadingTick = 0L;
        this.forgetCloseChaser();
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = this.companion.getTarget();
        return this.companion.isAlive() && target != null && target.isAlive() && this.companion.fightsAsCaster();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        if (CompanionSpells.isCasting(this.companion)) {
            CompanionSpells.cancel(this.companion);
        }
        this.companion.setCasterEngaged(false);
        this.companion.setAggressive(false);
        this.companion.getNavigation().stop();
        this.forgetRetreat();
        this.forgetCloseChaser();
    }

    @Override
    public void tick() {
        LivingEntity target = this.companion.getTarget();
        if (target == null) {
            return;
        }
        long now = this.companion.level().getGameTime();
        boolean sees = this.companion.getSensing().hasLineOfSight(target);
        if (CompanionSpells.isCasting(this.companion)) {
            if (CompanionSpells.isInTimedCast(this.companion)) {
                this.keepDistanceDuringTimedCast(target, sees, now);
            }
            return;
        }
        if (this.attackCasting.decideWhenDue(target, sees, now)) {
            return;
        }
        if (this.companion.fightsAsCaster()) {
            this.position(target, sees, now);
        }
    }

    private void position(LivingEntity target, boolean sees, long now) {
        if (this.companion.getMode() == CompanionMode.STAY) {
            this.companion.getNavigation().stop();
            return;
        }
        LivingEntity threat = this.nearestThreatInsideRetreatDistance(target, sees, now);
        if (threat != null) {
            this.backAway(target, threat, now, 1.0F);
            return;
        }
        this.forgetRetreat();
        double distance = this.companion.distanceTo(target);
        if (!sees || distance > APPROACH_BEYOND_DISTANCE) {
            if (this.companion.getProfile() == CombatProfile.CLERIC) {
                this.stayWithOwner(now);
            } else if (now >= this.nextMoveTick) {
                this.nextMoveTick = now + APPROACH_INTERVAL_TICKS;
                this.companion.getNavigation().moveTo(target, APPROACH_SPEED);
            }
        } else {
            this.companion.getNavigation().stop();
        }
    }

    private void stayWithOwner(long now) {
        LivingEntity owner = this.companion.getOwner();
        if (owner == null || this.companion.distanceTo(owner) <= OWNER_LEASH_DISTANCE) {
            this.companion.getNavigation().stop();
        } else if (now >= this.nextMoveTick) {
            this.nextMoveTick = now + APPROACH_INTERVAL_TICKS;
            this.companion.getNavigation().moveTo(owner, APPROACH_SPEED);
        }
    }

    @Nullable
    private LivingEntity nearestThreatInsideRetreatDistance(LivingEntity target, boolean sees, long now) {
        if (this.companion.getMode() == CompanionMode.STAY) {
            return null;
        }
        this.refreshCloseChaser(now);
        LivingEntity nearest = null;
        double nearestDistanceSqr = RETREAT_BELOW_DISTANCE * RETREAT_BELOW_DISTANCE;
        if (sees && this.companion.distanceToSqr(target) < nearestDistanceSqr) {
            nearest = target;
            nearestDistanceSqr = this.companion.distanceToSqr(target);
        }
        Monster chaser = this.closeChaser;
        if (chaser != null && chaser.isAlive() && this.companion.distanceToSqr(chaser) < nearestDistanceSqr) {
            nearest = chaser;
        }
        return nearest;
    }

    private void refreshCloseChaser(long now) {
        if (now < this.nextChaserScanTick) {
            return;
        }
        this.nextChaserScanTick = now + CHASER_SCAN_INTERVAL_TICKS;
        this.closeChaser = null;
        double nearestDistanceSqr = RETREAT_BELOW_DISTANCE * RETREAT_BELOW_DISTANCE;
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(CompanionThreatSensor.MELEE_THREAT_RADIUS)) {
            Monster hostile = reading.hostile();
            if (reading.distanceSqr() < nearestDistanceSqr && hostile.isAlive() && hostile.getTarget() == this.companion
                    && !reading.isRangedThreat() && reading.hasLineOfSight()) {
                this.closeChaser = hostile;
                nearestDistanceSqr = reading.distanceSqr();
            }
        }
    }

    private void forgetCloseChaser() {
        this.closeChaser = null;
        this.nextChaserScanTick = 0L;
    }

    private void keepDistanceDuringTimedCast(LivingEntity target, boolean sees, long now) {
        LivingEntity threat = this.nearestThreatInsideRetreatDistance(target, sees, now);
        if (threat != null) {
            this.backAway(target, threat, now, TIMED_CAST_PACE);
        } else {
            this.companion.getNavigation().stop();
        }
    }

    private void backAway(LivingEntity target, LivingEntity threat, long now, float pace) {
        this.companion.getNavigation().stop();
        this.companion.lookAt(target, FACING_TURN_DEGREES, FACING_TURN_DEGREES);
        if (now >= this.nextHeadingTick) {
            this.nextHeadingTick = now + HEADING_REFRESH_TICKS;
            this.retreatHeading = CompanionSteering.firstOpenHeading(this.companion, CompanionSteering.bearingAwayFrom(this.companion, threat));
        }
        if (this.retreatHeading == null) {
            if (++this.corneredTicks >= CORNERED_TICKS_BEFORE_MELEE) {
                this.companion.fallBackToMeleeUntil(now + CORNERED_MELEE_TICKS);
            }
            return;
        }
        this.corneredTicks = 0;
        CompanionSteering.walkBack(this.companion, this.retreatHeading, pace);
    }

    private void forgetRetreat() {
        this.retreatHeading = null;
        this.corneredTicks = 0;
    }
}
