package com.dorosz.dropzone.ai;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.stream.Collectors;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.formation.FormationResolver;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class CompanionFollowGoal extends FollowOwnerGoal {
    private static final int FAILED_REPATH_COOLDOWN_TICKS = 20;
    private static final int RECALCULATE_PATH_INTERVAL_TICKS = 10;
    private static final int STATIONARY_REPATH_INTERVAL_TICKS = 10;
    private static final int SLOT_PATH_ACCURACY = 0;

    private final CompanionEntity companion;
    private final double speedModifier;
    private final float startDistance;
    private final float stopDistance;
    private int timeToRecalcPath;
    private long lastFailedRepathTick = Long.MIN_VALUE;
    private long lastRepathTick = Long.MIN_VALUE;
    private boolean canContinueToUseJustReturnedFalse;
    private boolean catchingUp;

    public CompanionFollowGoal(CompanionEntity companion, double speedModifier, float startDistance, float stopDistance) {
        super(companion, speedModifier, startDistance, stopDistance);
        this.companion = companion;
        this.speedModifier = speedModifier;
        this.startDistance = startDistance;
        this.stopDistance = stopDistance;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    public static Vec3 followTarget(CompanionEntity companion, LivingEntity owner) {
        return FormationResolver.targetFor(companion, owner).map(Vec3::atBottomCenterOf).orElseGet(owner::position);
    }

    @Override
    public boolean canUse() {
        if (this.companion.getMode() != CompanionMode.FOLLOW) {
            return false;
        }
        LivingEntity owner = this.companion.getOwner();
        if (owner == null || this.companion.unableToMoveToOwner() || this.companion.isOnOrderedErrand()) {
            return false;
        }
        double distSqr = this.companion.distanceToSqr(followTarget(this.companion, owner));
        boolean canUse = distSqr >= (double) (this.startDistance * this.startDistance)
                || (FormationResolver.isOwnerMoving(owner) && distSqr > (double) (this.stopDistance * this.stopDistance));
        if (canUse && DebugSettings.hasPathDebugViewers()) {
            Dropzone.LOGGER.info("[dropzone-follow] {} canUse() -> true, starting", this.companion.getUUID());
        }
        return canUse;
    }

    @Override
    public void start() {
        super.start();
        this.timeToRecalcPath = 0;
        this.catchingUp = false;
        if (DebugSettings.hasPathDebugViewers()) {
            Dropzone.LOGGER.info("[dropzone-follow] {} start()", this.companion.getUUID());
        }
    }

    @Override
    public void tick() {
        LivingEntity owner = this.companion.getOwner();
        if (owner == null) {
            return;
        }
        boolean teleport = this.companion.shouldTryTeleportToOwner();
        if (!teleport) {
            this.companion.getLookControl().setLookAt(owner, 10.0F, (float) this.companion.getMaxHeadXRot());
        }
        if (--this.timeToRecalcPath <= 0) {
            this.timeToRecalcPath = this.adjustedTickDelay(RECALCULATE_PATH_INTERVAL_TICKS);
            if (teleport) {
                this.companion.tryToTeleportToOwner();
            } else {
                this.moveToFollowTarget(owner);
            }
        }
        this.catchingUp = CatchUpSprint.keepsSprinting(this.catchingUp, this.companion.distanceToSqr(owner),
                this.companion.distanceToSqr(followTarget(this.companion, owner)));
        this.companion.setSprintToMatchOwner(owner.isSprinting() || this.catchingUp);
    }

    @Override
    public void stop() {
        if (DebugSettings.hasPathDebugViewers()) {
            if (this.canContinueToUseJustReturnedFalse) {
                Dropzone.LOGGER.info("[dropzone-follow] {} stop() after canContinueToUse() returned false", this.companion.getUUID());
            } else {
                String runningGoals = this.companion.goalSelector.getAvailableGoals().stream()
                        .filter(WrappedGoal::isRunning)
                        .map(wrapped -> wrapped.getGoal().getClass().getSimpleName() + "(prio=" + wrapped.getPriority() + ")")
                        .collect(Collectors.joining(", "));
                LivingEntity target = this.companion.getTarget();
                StackTraceElement[] stack = new Throwable().getStackTrace();
                String callChain = Arrays.stream(stack, 0, Math.min(6, stack.length))
                        .map(StackTraceElement::toString)
                        .collect(Collectors.joining(" <- "));
                Dropzone.LOGGER.info(
                        "[dropzone-follow] {} stop() WITHOUT canContinueToUse() having just failed - target={} health={}/{} dismissalRequested={} - called from: {} - currently running goals: [{}]",
                        this.companion.getUUID(),
                        target != null ? target.getClass().getSimpleName() + " alive=" + target.isAlive() : "null",
                        this.companion.getHealth(), this.companion.getMaxHealth(),
                        this.companion.isDismissalRequested(),
                        callChain,
                        runningGoals);
            }
        }
        this.canContinueToUseJustReturnedFalse = false;
        this.catchingUp = false;
        this.companion.setSprintToMatchOwner(false);
        super.stop();
    }

    @Override
    public boolean canContinueToUse() {
        if (this.companion.getMode() != CompanionMode.FOLLOW) {
            logDrop("mode is " + this.companion.getMode() + ", not FOLLOW");
            return false;
        }
        if (this.companion.unableToMoveToOwner()) {
            logDrop("unableToMoveToOwner() is true");
            return false;
        }
        if (this.companion.isOnOrderedErrand()) {
            logDrop("an ordered errand is running");
            return false;
        }
        LivingEntity owner = this.companion.getOwner();
        if (owner == null) {
            logDrop("getOwner() returned null");
            return false;
        }
        double distSqr = this.companion.distanceToSqr(followTarget(this.companion, owner));
        boolean withinStopDistance = distSqr <= (double) (this.stopDistance * this.stopDistance);
        boolean ownerMoving = FormationResolver.isOwnerMoving(owner);
        if (this.companion.getNavigation().isDone()) {
            if (withinStopDistance) {
                if (!ownerMoving) {
                    logDrop("arrived at the follow target while the owner is standing still (distSqr=" + distSqr + ")");
                    return false;
                }
            } else if (this.navigationCanPathNow() && this.shouldWalkTowardOwner()) {
                this.repathIfAllowed(owner, ownerMoving);
            }
        }
        this.canContinueToUseJustReturnedFalse = false;
        return true;
    }

    private boolean shouldWalkTowardOwner() {
        return !this.companion.shouldTryTeleportToOwner() || this.companion.lastTeleportToOwnerFailed();
    }

    private boolean navigationCanPathNow() {
        return !(this.companion.getNavigation() instanceof CompanionPathNavigation navigation) || navigation.canPathNow();
    }

    private void repathIfAllowed(LivingEntity owner, boolean ownerMoving) {
        long tick = this.companion.level().getGameTime();
        boolean onFailureCooldown = this.lastFailedRepathTick != Long.MIN_VALUE
                && tick - this.lastFailedRepathTick < FAILED_REPATH_COOLDOWN_TICKS;
        boolean onStationaryInterval = !ownerMoving && this.lastRepathTick != Long.MIN_VALUE
                && tick - this.lastRepathTick < STATIONARY_REPATH_INTERVAL_TICKS;
        if (onFailureCooldown || onStationaryInterval) {
            if (DebugSettings.hasPathDebugViewers()) {
                Dropzone.LOGGER.info("[dropzone-follow] {} path done early, skipping repath - {}", this.companion.getUUID(),
                        onFailureCooldown ? "on failure cooldown" : "owner standing still, waiting out the repath interval");
            }
            return;
        }
        boolean repathed = this.moveToFollowTarget(owner);
        this.lastRepathTick = tick;
        this.lastFailedRepathTick = repathed ? Long.MIN_VALUE : tick;
        if (DebugSettings.hasPathDebugViewers()) {
            Dropzone.LOGGER.info("[dropzone-follow] {} path done early, repath -> {}", this.companion.getUUID(), repathed);
        }
    }

    private boolean moveToFollowTarget(LivingEntity owner) {
        Optional<BlockPos> slot = FormationResolver.targetFor(this.companion, owner);
        if (slot.isPresent()) {
            BlockPos pos = slot.get();
            Path path = this.companion.getNavigation().createPath(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, SLOT_PATH_ACCURACY);
            return path != null && this.companion.getNavigation().moveTo(path, this.speedModifier);
        }
        return this.companion.getNavigation().moveTo(owner, this.speedModifier);
    }

    private void logDrop(String reason) {
        if (DebugSettings.hasPathDebugViewers()) {
            Dropzone.LOGGER.info("[dropzone-follow] {} canContinueToUse() -> false: {}", this.companion.getUUID(), reason);
        }
        this.canContinueToUseJustReturnedFalse = true;
    }
}
