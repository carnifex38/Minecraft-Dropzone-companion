package com.dorosz.dropzone.ai.work;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.homebase.OpenChestHolder;
import com.dorosz.dropzone.homebase.ToolSupply;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.Item;

public class CompanionJobGoal extends Goal implements OpenChestHolder {
    private static final long EVALUATION_INTERVAL_TICKS = 40L;
    public static final long CHECKPOINT_INTERVAL_TICKS = 100L;

    private enum PendingYield {
        NONE,
        STRETCH_ENDED,
        HIGHER_TIER
    }

    private final CompanionEntity companion;
    private final Function<WorkJob, WorkJobBehavior> behaviors;
    private final TickThrottle evaluationThrottle;
    private final TickThrottle checkpointThrottle = new TickThrottle();
    private final Map<WorkJob, Long> idleRecheckDueTicks = new EnumMap<>(WorkJob.class);

    @Nullable
    private WorkJob activeJob;
    private PendingYield pendingYield = PendingYield.NONE;
    private boolean reselectImmediately;
    private boolean depositAttemptedThisBreak;
    private int depositTicksElapsed;
    private final ChestVisit depositVisit = new ChestVisit();
    private final ChestVisit toolVisit = new ChestVisit();
    private int toolFetchTicks;
    @Nullable
    private Class<? extends Item> fetchingTool;
    private boolean departing;
    private int departureTicks;
    private boolean behaviorDetached;
    @Nullable
    private BlockPos siteHeldThisJob;

    public CompanionJobGoal(CompanionEntity companion) {
        this(companion, WorkJobBehaviorRegistry::get);
    }

    public CompanionJobGoal(CompanionEntity companion, Function<WorkJob, WorkJobBehavior> behaviors) {
        this.companion = companion;
        this.behaviors = behaviors;
        this.evaluationThrottle = new TickThrottle(companion.getId() % EVALUATION_INTERVAL_TICKS);
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        this.forgetIdleWaitsUnlessAtHome();
        if (this.companion.getMode() != CompanionMode.HOME) {
            return false;
        }

        boolean forcedSwitch = this.companion.consumeForcedJobSwitch();
        WorkJob forcedJob = this.companion.forcedJob();
        if (forcedJob != null) {
            if (this.companion.mayWork(forcedJob) && this.isBehaviorActive(forcedJob)) {
                this.activeJob = forcedJob;
                return true;
            }
            this.companion.clearForcedJob();
        }

        if (this.companion.isOnBreak()) {
            return !this.depositAttemptedThisBreak && CompanionBreakController.canAttemptDeposit(this.companion);
        }

        boolean bypassThrottle = forcedSwitch || this.reselectImmediately;
        this.reselectImmediately = false;
        long time = this.companion.level().getGameTime();
        if (!bypassThrottle) {
            if (!this.evaluationThrottle.ready(time, EVALUATION_INTERVAL_TICKS)) {
                return false;
            }
            this.companion.restFromWork((int) EVALUATION_INTERVAL_TICKS);
        }

        this.forgetIdleWaitsOfDisabledJobs();
        Optional<WorkJob> selected = WorkJobScheduler.selectEligibleJob(this.rankedCandidates(), job -> this.hasWorkWhenChecked(job, time));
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
        if (this.departing) {
            return true;
        }
        if (this.behaviorDetached) {
            return false;
        }
        if (this.companion.isForcedJobSwitchPending() && this.companion.forcedJob() != this.activeJob) {
            return false;
        }
        this.rememberHeldSite();
        if (!this.companion.mayWork(this.activeJob) || !this.isBehaviorActive(this.activeJob)) {
            return this.startDeparture();
        }
        boolean checkpoint = this.companion.consumeWorkCheckpoint();
        if (checkpoint && this.checkpointThrottle.ready(this.companion.level().getGameTime(), CHECKPOINT_INTERVAL_TICKS)) {
            if (this.companion.isWorkStretchExhausted()) {
                this.pendingYield = PendingYield.STRETCH_ENDED;
                return this.startDeparture();
            }
            if (this.activeJob != this.companion.forcedJob() && this.higherTierJobHasWork()) {
                this.pendingYield = PendingYield.HIGHER_TIER;
                return this.startDeparture();
            }
        }
        return true;
    }

    private boolean startDeparture() {
        if (this.fetchingTool != null) {
            return false;
        }
        this.detachBehavior(this.classifyLoss());
        if (!CompanionBreakController.hasDepositWork(this.companion)) {
            return false;
        }
        this.departing = true;
        this.departureTicks = 0;
        CompanionBreakController.beginDepositTrip(this.companion, this.depositVisit);
        return true;
    }

    private void detachBehavior(ControlLossReason reason) {
        this.rememberHeldSite();
        boolean stillAtHome = this.companion.getMode() == CompanionMode.HOME;
        this.companion.rememberLastWorkSite(stillAtHome ? this.siteHeldThisJob : null);
        WorkJobBehavior behavior = this.behaviors.apply(this.activeJob);
        if (behavior != null) {
            behavior.onLoseControl(this.companion, reason);
        }
        this.companion.markJobServed(this.activeJob);
        this.behaviorDetached = true;
    }

    private void rememberHeldSite() {
        this.companion.activeWorkSitePos().ifPresent(pos -> this.siteHeldThisJob = pos);
    }

    @Override
    public void start() {
        if (this.activeJob == null) {
            this.depositTicksElapsed = 0;
            CompanionBreakController.beginDepositTrip(this.companion, this.depositVisit);
            return;
        }
        this.companion.setWorkJobRunning(true);
        this.departing = false;
        this.behaviorDetached = false;
        this.siteHeldThisJob = null;
        WorkJobBehavior behavior = this.behaviors.apply(this.activeJob);
        if (behavior == null) {
            return;
        }
        Class<? extends Item> tool = behavior.preferredTool(this.companion);
        if (tool != null && !this.companion.hasToolType(tool) && this.companion.level() instanceof ServerLevel level
                && ToolSupply.beginFetchRoute(this.companion, level, this.toolVisit, tool)) {
            this.fetchingTool = tool;
            this.toolFetchTicks = 0;
            return;
        }
        behavior.onGainControl(this.companion);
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
        if (this.departing) {
            this.departureTicks++;
            if (CompanionBreakController.tickDepositTrip(this.companion, this.departureTicks, this.depositVisit)) {
                this.departing = false;
            }
            return;
        }
        this.companion.addWorkedTick();
        WorkJobBehavior behavior = this.behaviors.apply(this.activeJob);
        if (behavior == null) {
            return;
        }
        if (this.fetchingTool != null) {
            this.toolFetchTicks++;
            if (!ToolSupply.tick(this.companion, this.toolFetchTicks, this.fetchingTool, this.toolVisit)) {
                return;
            }
            if (!this.companion.hasToolType(this.fetchingTool)) {
                this.companion.markToolFetchAttempt(this.companion.level().getGameTime());
            }
            this.fetchingTool = null;
            behavior.onGainControl(this.companion);
            return;
        }
        behavior.tick(this.companion);
        this.rememberHeldSite();
    }

    @Override
    public void closeOpenChests() {
        ChestTripController.abandon(this.companion, this.depositVisit);
        ChestTripController.abandon(this.companion, this.toolVisit);
    }

    @Override
    public void stop() {
        if (this.activeJob == null) {
            ChestTripController.abandon(this.companion, this.depositVisit);
            return;
        }
        if (this.fetchingTool != null) {
            ChestTripController.abandon(this.companion, this.toolVisit);
            this.fetchingTool = null;
        }
        if (this.departing) {
            ChestTripController.abandon(this.companion, this.depositVisit);
            this.departing = false;
        }
        if (!this.behaviorDetached) {
            this.detachBehavior(this.classifyLoss());
        }
        this.behaviorDetached = false;
        if (this.pendingYield == PendingYield.STRETCH_ENDED) {
            this.companion.resetWorkStretch();
            if (this.companion.isBreaksEnabled()) {
                this.depositAttemptedThisBreak = false;
                CompanionBreakController.startBreak(this.companion);
            } else {
                this.reselectImmediately = true;
            }
        } else if (this.pendingYield == PendingYield.HIGHER_TIER) {
            this.reselectImmediately = true;
        }
        this.pendingYield = PendingYield.NONE;
        this.activeJob = null;
        this.siteHeldThisJob = null;
        this.companion.setWorkJobRunning(false);
    }

    private ControlLossReason classifyLoss() {
        if (this.pendingYield != PendingYield.NONE) {
            return ControlLossReason.YIELDED;
        }
        WorkJobBehavior behavior = this.behaviors.apply(this.activeJob);
        boolean stillWantsControl = behavior != null && this.companion.getMode() == CompanionMode.HOME && behavior.isActive(this.companion);
        return stillWantsControl ? ControlLossReason.INTERRUPTED : ControlLossReason.RELEASED;
    }

    private boolean higherTierJobHasWork() {
        int activeTier = this.companion.getJobTier(this.activeJob);
        long time = this.companion.level().getGameTime();
        for (WorkJob candidate : this.rankedCandidates()) {
            if (this.companion.getJobTier(candidate) >= activeTier) {
                return false;
            }
            if (candidate != this.activeJob && this.hasWorkWhenChecked(candidate, time)) {
                return true;
            }
        }
        return false;
    }

    private List<WorkJob> rankedCandidates() {
        return WorkJobScheduler.rank(this.companion::isJobEnabled, this.companion::getJobTier, this.companion::lastServedTick);
    }

    @Nullable
    public WorkJob activeJob() {
        return this.activeJob;
    }

    private boolean hasWorkWhenChecked(WorkJob job, long now) {
        WorkJobBehavior behavior = this.behaviors.apply(job);
        if (behavior == null) {
            return false;
        }
        long idleRecheckTicks = behavior.idleRecheckTicks();
        if (idleRecheckTicks <= EVALUATION_INTERVAL_TICKS) {
            return behavior.isActive(this.companion);
        }
        Long dueTick = this.idleRecheckDueTicks.get(job);
        if (dueTick != null && now < dueTick) {
            return false;
        }
        if (behavior.isActive(this.companion)) {
            this.idleRecheckDueTicks.remove(job);
            return true;
        }
        this.idleRecheckDueTicks.put(job, now + idleRecheckTicks);
        return false;
    }

    private void forgetIdleWaitsOfDisabledJobs() {
        this.idleRecheckDueTicks.keySet().removeIf(job -> !this.companion.mayWork(job));
    }

    private void forgetIdleWaitsUnlessAtHome() {
        if (this.companion.getMode() != CompanionMode.HOME) {
            this.idleRecheckDueTicks.clear();
        }
    }

    private boolean isBehaviorActive(WorkJob job) {
        WorkJobBehavior behavior = this.behaviors.apply(job);
        return behavior != null && behavior.isActive(this.companion);
    }
}
