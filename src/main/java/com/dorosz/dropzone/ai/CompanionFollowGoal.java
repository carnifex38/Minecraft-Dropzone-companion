package com.dorosz.dropzone.ai;

import java.util.Arrays;
import java.util.stream.Collectors;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import java.util.EnumSet;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

public class CompanionFollowGoal extends FollowOwnerGoal {
    private static final int FAILED_REPATH_COOLDOWN_TICKS = 5;

    private final CompanionEntity companion;
    private final double speedModifier;
    private final float stopDistance;
    private long lastFailedRepathTick = Long.MIN_VALUE;
    private boolean canContinueToUseJustReturnedFalse;

    public CompanionFollowGoal(CompanionEntity companion, double speedModifier, float startDistance, float stopDistance) {
        super(companion, speedModifier, startDistance, stopDistance);
        this.companion = companion;
        this.speedModifier = speedModifier;
        this.stopDistance = stopDistance;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.companion.getMode() != CompanionMode.FOLLOW) {
            return false;
        }
        boolean canUse = super.canUse();
        if (canUse && DebugSettings.hasPathDebugViewers()) {
            Dropzone.LOGGER.info("[dropzone-follow] {} canUse() -> true, starting", this.companion.getUUID());
        }
        return canUse;
    }

    @Override
    public void start() {
        super.start();
        if (DebugSettings.hasPathDebugViewers()) {
            Dropzone.LOGGER.info("[dropzone-follow] {} start()", this.companion.getUUID());
        }
    }

    @Override
    public void tick() {
        super.tick();
        LivingEntity owner = this.companion.getOwner();
        this.companion.setSprintToMatchOwner(owner != null && owner.isSprinting());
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
        LivingEntity owner = this.companion.getOwner();
        if (owner == null) {
            logDrop("getOwner() returned null");
            return false;
        }
        double distSqr = this.companion.distanceToSqr(owner);
        if (distSqr <= (double) (this.stopDistance * this.stopDistance)) {
            logDrop("within stopDistance (distSqr=" + distSqr + ")");
            return false;
        }
        if (this.companion.getNavigation().isDone()) {
            long tick = this.companion.level().getGameTime();
            boolean onFailureCooldown = this.lastFailedRepathTick != Long.MIN_VALUE
                    && tick - this.lastFailedRepathTick < FAILED_REPATH_COOLDOWN_TICKS;
            if (onFailureCooldown) {
                if (DebugSettings.hasPathDebugViewers()) {
                    Dropzone.LOGGER.info("[dropzone-follow] {} path done early, skipping repath - on failure cooldown ({} ticks left)",
                            this.companion.getUUID(), FAILED_REPATH_COOLDOWN_TICKS - (tick - this.lastFailedRepathTick));
                }
            } else {
                boolean repathed = this.companion.getNavigation().moveTo(owner, this.speedModifier);
                this.lastFailedRepathTick = repathed ? Long.MIN_VALUE : tick;
                if (DebugSettings.hasPathDebugViewers()) {
                    Dropzone.LOGGER.info("[dropzone-follow] {} path done early, repath -> {}", this.companion.getUUID(), repathed);
                }
            }
        }
        this.canContinueToUseJustReturnedFalse = false;
        return true;
    }

    private void logDrop(String reason) {
        if (DebugSettings.hasPathDebugViewers()) {
            Dropzone.LOGGER.info("[dropzone-follow] {} canContinueToUse() -> false: {}", this.companion.getUUID(), reason);
        }
        this.canContinueToUseJustReturnedFalse = true;
    }
}
