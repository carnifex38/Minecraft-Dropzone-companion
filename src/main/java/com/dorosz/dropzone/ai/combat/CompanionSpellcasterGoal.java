package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.compat.SpellcastingIntegration.Readiness;
import com.dorosz.dropzone.compat.SpellcastingIntegration.Role;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.CompanionSpells;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class CompanionSpellcasterGoal extends Goal {

    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final int DECISION_INTERVAL_TICKS = 5;
    private static final int MIN_CAST_INTERVAL_TICKS = 20;
    private static final int MAX_CAST_INTERVAL_TICKS = 35;
    private static final double RETREAT_BELOW_DISTANCE = 6.0D;
    private static final double APPROACH_BEYOND_DISTANCE = 14.0D;
    private static final double OWNER_LEASH_DISTANCE = 14.0D;
    private static final double[] RETREAT_ANGLES_DEGREES = {0.0D, 45.0D, -45.0D};
    private static final double[] RETREAT_STEPS = {8.0D, 5.0D};
    private static final double RETREAT_MIN_GAIN = 2.0D;
    private static final double RETREAT_SPEED = 1.2D;
    private static final double APPROACH_SPEED = 1.0D;
    private static final long RETREAT_INTERVAL_TICKS = 15L;
    private static final long APPROACH_INTERVAL_TICKS = 10L;
    private static final int SHORT_WAIT_TICKS = 30;
    private static final int MIN_MELEE_TICKS = 40;
    private static final int MAX_MELEE_TICKS = 200;
    private static final long CORNERED_MELEE_TICKS = 60L;
    private static final int RETREAT_FAILURES_BEFORE_MELEE = 2;

    private final CompanionEntity companion;
    private long nextCheckTick;
    private long nextDecisionTick;
    private long nextCastTick;
    private long nextMoveTick;
    private int retreatFailures;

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
        this.retreatFailures = 0;
        this.nextDecisionTick = 0L;
        this.nextMoveTick = 0L;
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
    }

    @Override
    public void tick() {
        LivingEntity target = this.companion.getTarget();
        if (target == null) {
            return;
        }
        long now = this.companion.level().getGameTime();
        if (CompanionSpells.isCasting(this.companion)) {
            if (CompanionSpells.holdsStill(this.companion)) {
                this.companion.getNavigation().stop();
            }
            return;
        }
        boolean sees = this.companion.getSensing().hasLineOfSight(target);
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
        double distance = this.companion.distanceTo(target);
        if (sees && distance < RETREAT_BELOW_DISTANCE) {
            this.retreat(target, now);
        } else if (!sees || distance > APPROACH_BEYOND_DISTANCE) {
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

    private void retreat(LivingEntity target, long now) {
        if (now < this.nextMoveTick) {
            return;
        }
        this.nextMoveTick = now + RETREAT_INTERVAL_TICKS;
        if (this.retreatFrom(target)) {
            this.retreatFailures = 0;
        } else if (++this.retreatFailures >= RETREAT_FAILURES_BEFORE_MELEE) {
            this.companion.fallBackToMeleeUntil(now + CORNERED_MELEE_TICKS);
        }
    }

    private boolean retreatFrom(LivingEntity target) {
        Vec3 offset = this.companion.position().subtract(target.position());
        Vec3 flat = new Vec3(offset.x, 0.0D, offset.z);
        if (flat.lengthSqr() < 1.0E-4D) {
            float yaw = this.companion.getRandom().nextFloat() * ((float) Math.PI * 2.0F);
            flat = new Vec3(Mth.cos(yaw), 0.0D, Mth.sin(yaw));
        }
        flat = flat.normalize();
        PathNavigation navigation = this.companion.getNavigation();
        double currentDistance = this.companion.distanceTo(target);
        for (double angle : RETREAT_ANGLES_DEGREES) {
            Vec3 direction = flat.yRot((float) Math.toRadians(angle));
            for (double step : RETREAT_STEPS) {
                Path path = navigation.createPath(BlockPos.containing(this.companion.position().add(direction.scale(step))), 0);
                if (path != null && path.canReach() && path.getNodeCount() > 0
                        && Math.sqrt(path.getEndNode().asVec3().distanceToSqr(target.position())) > currentDistance + RETREAT_MIN_GAIN
                        && navigation.moveTo(path, RETREAT_SPEED)) {
                    return true;
                }
            }
        }
        return false;
    }
}
