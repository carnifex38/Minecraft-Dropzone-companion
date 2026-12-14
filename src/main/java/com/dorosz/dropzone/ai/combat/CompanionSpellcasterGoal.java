package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import javax.annotation.Nullable;

import com.dorosz.dropzone.compat.SpellcastingIntegration.Readiness;
import com.dorosz.dropzone.compat.SpellcastingIntegration.Role;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.CompanionSpells;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

public class CompanionSpellcasterGoal extends Goal {

    public static final float TIMED_CAST_PACE = 0.5F;

    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final int DECISION_INTERVAL_TICKS = 5;
    private static final int MIN_CAST_INTERVAL_TICKS = 20;
    private static final int MAX_CAST_INTERVAL_TICKS = 35;
    private static final double RETREAT_BELOW_DISTANCE = 6.0D;
    private static final double APPROACH_BEYOND_DISTANCE = 14.0D;
    private static final double OWNER_LEASH_DISTANCE = 14.0D;
    private static final double APPROACH_SPEED = 1.0D;
    private static final long HEADING_REFRESH_TICKS = 3L;
    private static final float FACING_TURN_DEGREES = 30.0F;
    private static final long APPROACH_INTERVAL_TICKS = 10L;
    private static final int SHORT_WAIT_TICKS = 30;
    private static final int MIN_MELEE_TICKS = 40;
    private static final int MAX_MELEE_TICKS = 200;
    private static final long CORNERED_MELEE_TICKS = 60L;
    private static final int CORNERED_TICKS_BEFORE_MELEE = 30;

    private final CompanionEntity companion;
    private long nextCheckTick;
    private long nextDecisionTick;
    private long nextCastTick;
    private long nextMoveTick;
    private long nextHeadingTick;
    private int corneredTicks;
    @Nullable
    private Vec3 retreatHeading;

    public CompanionSpellcasterGoal(CompanionEntity companion) {
        this.companion = companion;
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
        this.nextDecisionTick = 0L;
        this.nextMoveTick = 0L;
        this.nextHeadingTick = 0L;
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
        if (now >= this.nextDecisionTick) {
            this.nextDecisionTick = now + DECISION_INTERVAL_TICKS;
            if (this.decide(target, sees, now)) {
                return;
            }
        }
        if (this.companion.fightsAsCaster()) {
            this.position(target, sees, now);
        }
    }

    private boolean decide(LivingEntity target, boolean sees, long now) {
        if (CompanionSpells.readiness(this.companion, Role.ATTACK) != Readiness.READY) {
            int wait = CompanionSpells.ticksUntilReady(this.companion, Role.ATTACK);
            if (wait > SHORT_WAIT_TICKS) {
                this.companion.fallBackToMeleeUntil(now + Math.max(MIN_MELEE_TICKS, Math.min(wait, MAX_MELEE_TICKS)));
                return true;
            }
            return false;
        }
        if (!sees || now < this.nextCastTick || !CompanionSpells.canCast(this.companion, Role.ATTACK, target)) {
            return false;
        }
        boolean began = CompanionSpells.begin(this.companion, Role.ATTACK, target);
        int interval = began
                ? MIN_CAST_INTERVAL_TICKS + this.companion.getRandom().nextInt(MAX_CAST_INTERVAL_TICKS - MIN_CAST_INTERVAL_TICKS + 1)
                : DECISION_INTERVAL_TICKS * 2;
        this.nextCastTick = now + interval;
        return began;
    }

    private void position(LivingEntity target, boolean sees, long now) {
        if (this.companion.getMode() == CompanionMode.STAY) {
            this.companion.getNavigation().stop();
            return;
        }
        if (this.isTooClose(target, sees)) {
            this.backAway(target, now, 1.0F);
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

    private boolean isTooClose(LivingEntity target, boolean sees) {
        return sees && this.companion.getMode() != CompanionMode.STAY && this.companion.distanceTo(target) < RETREAT_BELOW_DISTANCE;
    }

    private void keepDistanceDuringTimedCast(LivingEntity target, boolean sees, long now) {
        if (this.isTooClose(target, sees)) {
            this.backAway(target, now, TIMED_CAST_PACE);
        } else {
            this.companion.getNavigation().stop();
        }
    }

    private void backAway(LivingEntity target, long now, float pace) {
        this.companion.getNavigation().stop();
        this.companion.lookAt(target, FACING_TURN_DEGREES, FACING_TURN_DEGREES);
        if (now >= this.nextHeadingTick) {
            this.nextHeadingTick = now + HEADING_REFRESH_TICKS;
            this.retreatHeading = CompanionSteering.firstOpenHeading(this.companion, CompanionSteering.bearingAwayFrom(this.companion, target));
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
