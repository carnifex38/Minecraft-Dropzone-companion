package com.dorosz.dropzone.ai.mining;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class CompanionMiningState {
    private final FailedTargetTracker failedTargets = new FailedTargetTracker();
    private final ScanBackoff siteScanBackoff = new ScanBackoff();

    @Nullable
    private BlockPos targetPos;
    @Nullable
    private BlockState buildExpectedState;
    private int approachTicks;
    private int approachTimeoutTicks;
    private boolean stuckRecoveryDugThisApproach;
    private boolean everUnreachableThisApproach;

    @Nullable
    private BlockPos activeSitePos;
    @Nullable
    private WorkSiteJobType activeSiteTask;
    @Nullable
    private BranchBuildState branchBuildState;
    @Nullable
    private QuarryDigState quarryDigState;

    private final ChestVisit toolVisit = new ChestVisit();
    private int toolFetchTicks;
    @Nullable
    private BlockPos breakingPos;
    private int breakProgressTicks;
    private int breakRequiredTicks;
    private boolean skipsBreakTime;
    private long lastMissingToolNoticeTick = Long.MIN_VALUE;

    public ChestVisit toolVisit() {
        return this.toolVisit;
    }

    public int toolFetchTicks() {
        return this.toolFetchTicks;
    }

    public int incrementToolFetchTicks() {
        return ++this.toolFetchTicks;
    }

    public void resetToolFetch() {
        this.toolFetchTicks = 0;
    }

    public boolean skipsBreakTime() {
        return this.skipsBreakTime;
    }

    public void setSkipsBreakTime(boolean skipsBreakTime) {
        this.skipsBreakTime = skipsBreakTime;
    }

    @Nullable
    public BlockPos breakingPos() {
        return this.breakingPos;
    }

    public boolean isBreaking(BlockPos pos) {
        return pos.equals(this.breakingPos);
    }

    public void beginBreaking(BlockPos pos, int requiredTicks) {
        this.breakingPos = pos.immutable();
        this.breakProgressTicks = 0;
        this.breakRequiredTicks = requiredTicks;
    }

    public int advanceBreaking() {
        return ++this.breakProgressTicks;
    }

    public int breakProgressTicks() {
        return this.breakProgressTicks;
    }

    public int breakRequiredTicks() {
        return this.breakRequiredTicks;
    }

    public void clearBreaking() {
        this.breakingPos = null;
        this.breakProgressTicks = 0;
        this.breakRequiredTicks = 0;
    }

    public long lastMissingToolNoticeTick() {
        return this.lastMissingToolNoticeTick;
    }

    public void markMissingToolNotice(long tick) {
        this.lastMissingToolNoticeTick = tick;
    }

    @Nullable
    public BlockPos activeSitePos() {
        return this.activeSitePos;
    }

    @Nullable
    public WorkSiteJobType activeSiteTask() {
        return this.activeSiteTask;
    }

    public void setActiveSite(BlockPos pos, WorkSiteJobType task) {
        this.activeSitePos = pos;
        this.activeSiteTask = task;
        this.siteScanBackoff.clear();
    }

    public void clearActiveSite() {
        this.activeSitePos = null;
        this.activeSiteTask = null;
        this.branchBuildState = null;
        this.quarryDigState = null;
        this.failedTargets.clear();
        this.siteScanBackoff.clear();
    }

    public ScanBackoff siteScanBackoff() {
        return this.siteScanBackoff;
    }

    @Nullable
    public BranchBuildState branchBuildState() {
        return this.branchBuildState;
    }

    public void setBranchBuildState(BranchBuildState branchBuildState) {
        this.branchBuildState = branchBuildState;
    }

    @Nullable
    public QuarryDigState quarryDigState() {
        return this.quarryDigState;
    }

    public void setQuarryDigState(QuarryDigState quarryDigState) {
        this.quarryDigState = quarryDigState;
    }

    @Nullable
    public BlockPos targetPos() {
        return this.targetPos;
    }

    @Nullable
    public BlockState buildExpectedState() {
        return this.buildExpectedState;
    }

    public void setTarget(BlockPos pos) {
        this.targetPos = pos;
        this.buildExpectedState = null;
        this.approachTicks = 0;
        this.approachTimeoutTicks = 0;
        this.stuckRecoveryDugThisApproach = false;
        this.everUnreachableThisApproach = false;
    }

    public void setBuildTarget(BlockPos pos, BlockState expected) {
        this.targetPos = pos;
        this.buildExpectedState = expected;
        this.approachTicks = 0;
        this.approachTimeoutTicks = 0;
        this.stuckRecoveryDugThisApproach = false;
        this.everUnreachableThisApproach = false;
    }

    public void clearTarget() {
        this.targetPos = null;
        this.buildExpectedState = null;
        this.approachTicks = 0;
        this.approachTimeoutTicks = 0;
        this.stuckRecoveryDugThisApproach = false;
        this.everUnreachableThisApproach = false;
    }

    public int incrementApproachTicks() {
        return ++this.approachTicks;
    }

    public int approachTimeoutTicks() {
        return this.approachTimeoutTicks;
    }

    public void setApproachTimeoutTicks(int ticks) {
        this.approachTimeoutTicks = ticks;
    }

    public boolean stuckRecoveryDugThisApproach() {
        return this.stuckRecoveryDugThisApproach;
    }

    public void markStuckRecoveryDug() {
        this.stuckRecoveryDugThisApproach = true;
    }

    public boolean everUnreachableThisApproach() {
        return this.everUnreachableThisApproach;
    }

    public void markUnreachableThisApproach() {
        this.everUnreachableThisApproach = true;
    }

    public FailedTargetTracker failedTargets() {
        return this.failedTargets;
    }

    public void reset() {
        this.clearTarget();
        this.clearActiveSite();
    }
}
