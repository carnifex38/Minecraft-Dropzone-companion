package com.dorosz.dropzone.ai.work;

import java.util.EnumSet;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionJobGoal extends Goal {
    private static final long EVALUATION_INTERVAL_TICKS = 40L;

    private final CompanionEntity companion;
    private final TickThrottle throttle;

    @Nullable
    private WorkJob activeJob;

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

        long time = this.companion.level().getGameTime();
        if (!this.throttle.ready(time, EVALUATION_INTERVAL_TICKS)) {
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
        if (this.companion.getMode() != CompanionMode.HOME || this.activeJob == null) {
            return false;
        }
        WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(this.activeJob);
        return behavior != null && behavior.isActive(this.companion);
    }

    @Override
    public void start() {
        this.companion.setWorkJobRunning(true);
        WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(this.activeJob);
        if (behavior != null) {
            behavior.onGainControl(this.companion);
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
            boolean stillWantsControl = this.companion.getMode() == CompanionMode.HOME && behavior.isActive(this.companion);
            behavior.onLoseControl(this.companion, stillWantsControl ? ControlLossReason.INTERRUPTED : ControlLossReason.RELEASED);
        }
        this.activeJob = null;
        this.companion.setWorkJobRunning(false);
    }

    @Nullable
    public WorkJob activeJob() {
        return this.activeJob;
    }
}
