package com.dorosz.dropzone.ai.work;

import java.util.EnumSet;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionJobGoal extends Goal {
    private static final long EVALUATION_INTERVAL_TICKS = 40L;

    private final CompanionEntity companion;
    private final TickThrottle throttle;

    @Nullable
    private WorkJob activeJob;
    private boolean depositAttemptedThisBreak;
    private int depositTicksElapsed;
    private final ChestVisit depositVisit = new ChestVisit();

    public CompanionJobGoal(CompanionEntity companion) {
        this.companion = companion;
        this.throttle = new TickThrottle(companion.getId() % EVALUATION_INTERVAL_TICKS);
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.companion.getMode() != CompanionMode.HOME) {
            return false;
        }

        if (this.companion.isOnBreak()) {
            return !this.depositAttemptedThisBreak && CompanionBreakController.canAttemptDeposit(this.companion);
        }

        boolean forced = this.companion.consumeForcedJobCheck();
        long time = this.companion.level().getGameTime();
        if (!forced && !this.throttle.ready(time, EVALUATION_INTERVAL_TICKS)) {
            return false;
        }

        Optional<WorkJob> selected = WorkJobScheduler.selectEligibleJob(
                this.companion.getWorkJobOrder(),
                this.companion::isJobEnabled,
                job -> {
                    WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(job);
                    return behavior != null && behavior.isActive(this.companion);
                }
        );
        this.activeJob = selected.orElse(null);
        return this.activeJob != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.companion.getMode() != CompanionMode.HOME) {
            return false;
        }
        if (this.activeJob == null) {
            return !this.depositAttemptedThisBreak && CompanionBreakController.canAttemptDeposit(this.companion);
        }
        if (!this.companion.isJobEnabled(this.activeJob)) {
            return false;
        }
        WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(this.activeJob);
        return behavior != null && behavior.isActive(this.companion);
    }

    @Override
    public void start() {
        if (this.activeJob == null) {
            this.depositTicksElapsed = 0;
            this.depositVisit.clear();
            CompanionBreakController.beginDepositTrip(this.companion);
            return;
        }
        this.companion.setWorkJobRunning(true);
        this.companion.beginJobTimerSlice();
        WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(this.activeJob);
        if (behavior != null) {
            behavior.onGainControl(this.companion);
        }
    }

    @Override
    public void tick() {
        if (this.activeJob == null) {
            this.depositTicksElapsed++;
            if (CompanionBreakController.tickDepositTrip(this.companion, this.depositTicksElapsed, this.depositVisit)) {
                this.depositAttemptedThisBreak = true;
            }
            return;
        }
        WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(this.activeJob);
        if (behavior != null) {
            behavior.tick(this.companion);
        }
    }

    @Override
    public void stop() {
        if (this.activeJob == null) {
            ChestTripController.abandon(this.companion, this.depositVisit);
            return;
        }
        WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(this.activeJob);
        if (behavior != null) {
            boolean stillWantsControl = this.companion.getMode() == CompanionMode.HOME && behavior.isActive(this.companion);
            ControlLossReason reason = stillWantsControl ? ControlLossReason.INTERRUPTED : ControlLossReason.RELEASED;
            behavior.onLoseControl(this.companion, reason);
            if (reason == ControlLossReason.RELEASED && this.companion.isBreaksEnabled()) {
                this.depositAttemptedThisBreak = false;
                CompanionBreakController.startBreak(this.companion);
            }
        }
        this.activeJob = null;
        this.companion.setWorkJobRunning(false);
        this.companion.clearJobTimerSlice();
    }

    @Nullable
    public WorkJob activeJob() {
        return this.activeJob;
    }
}
