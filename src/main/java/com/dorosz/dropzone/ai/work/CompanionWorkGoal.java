package com.dorosz.dropzone.ai.work;

import java.util.EnumSet;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionWorkGoal extends Goal {
    private static final long EVALUATION_INTERVAL_TICKS = 40L;
    private static final long DEBUG_SKIP_WINDOW_TICKS = 20L * 10L;

    private final CompanionEntity companion;
    private final TickThrottle throttle;

    @Nullable
    private WorkJob activeJob;

    @Nullable
    private WorkJob debugSkippedJob;
    private long debugSkipUntilTick;

    public CompanionWorkGoal(CompanionEntity companion) {
        this.companion = companion;
        this.throttle = new TickThrottle(companion.getId() % EVALUATION_INTERVAL_TICKS);
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.companion.getMode() != CompanionMode.HOME) {
            return false;
        }

        long time = this.companion.level().getGameTime();
        if (!this.throttle.ready(time, EVALUATION_INTERVAL_TICKS)) {
            return false;
        }

        Optional<WorkJob> selected = WorkJobScheduler.selectEligibleJob(
                this.companion.getWorkJobOrder(),
                job -> this.companion.isJobEnabled(job) && !this.isDebugSkipped(job),
                job -> {
                    WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(job);
                    return behavior != null && behavior.isDomainReady(this.companion);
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
        if (this.activeJob == null || this.isDebugSkipped(this.activeJob)) {
            return false;
        }
        WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(this.activeJob);
        return behavior != null && behavior.isDomainReady(this.companion);
    }

    @Override
    public void start() {
        WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(this.activeJob);
        if (behavior != null) {
            behavior.start(this.companion);
        }
    }

    @Override
    public void tick() {
        WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(this.activeJob);
        if (behavior != null) {
            behavior.tick(this.companion);
        }
    }

    @Override
    public void stop() {
        WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(this.activeJob);
        if (behavior != null) {
            behavior.stop(this.companion);
        }
        this.activeJob = null;
    }

    @Nullable
    public WorkJob activeJob() {
        return this.activeJob;
    }

    public void debugForceEvaluationNow() {
        this.throttle.forceReady();
    }

    @Nullable
    public WorkJob debugSkipCurrentJob() {
        WorkJob toSkip = this.activeJob;
        if (toSkip == null) {
            toSkip = WorkJobScheduler.selectEligibleJob(
                    this.companion.getWorkJobOrder(),
                    this.companion::isJobEnabled,
                    job -> {
                        WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(job);
                        return behavior != null && behavior.isDomainReady(this.companion);
                    }
            ).orElse(null);
        }
        if (toSkip == null) {
            return null;
        }
        this.debugSkippedJob = toSkip;
        this.debugSkipUntilTick = this.companion.level().getGameTime() + DEBUG_SKIP_WINDOW_TICKS;
        this.throttle.forceReady();
        return toSkip;
    }

    private boolean isDebugSkipped(WorkJob job) {
        return job == this.debugSkippedJob && this.companion.level().getGameTime() < this.debugSkipUntilTick;
    }
}
