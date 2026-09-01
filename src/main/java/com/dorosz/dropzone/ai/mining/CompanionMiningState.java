package com.dorosz.dropzone.ai.mining;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.WorkSiteJobType;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class CompanionMiningState {
    private final FailedTargetTracker failedTargets = new FailedTargetTracker();

    @Nullable
    private BlockPos targetPos;
    @Nullable
    private BlockState buildExpectedState;
    private int approachTicks;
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
    }

    public void clearActiveSite() {
        this.activeSitePos = null;
        this.activeSiteTask = null;
        this.branchBuildState = null;
        this.quarryDigState = null;
        this.failedTargets.clear();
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
        this.stuckRecoveryDugThisApproach = false;
        this.everUnreachableThisApproach = false;
    }

    /**
     * Like {@link #setTarget(BlockPos)}, but for a staircase-building target, which additionally
     * needs to remember what block state that position is expected to become once mined and/or
     * placed - {@link CompanionMiningController} and {@link com.dorosz.dropzone.worksite.BranchGeometry}
     * both need this on the tick the target is actually acted on, and re-deriving it there would mean
     * re-running the whole staircase scan a second time for no reason.
     */
    public void setBuildTarget(BlockPos pos, BlockState expected) {
        this.targetPos = pos;
        this.buildExpectedState = expected;
        this.approachTicks = 0;
        this.stuckRecoveryDugThisApproach = false;
        this.everUnreachableThisApproach = false;
    }

    public void clearTarget() {
        this.targetPos = null;
        this.buildExpectedState = null;
        this.approachTicks = 0;
        this.stuckRecoveryDugThisApproach = false;
        this.everUnreachableThisApproach = false;
    }

    public int incrementApproachTicks() {
        return ++this.approachTicks;
    }

    /**
     * Whether stuck-recovery digging (see {@link CompanionMiningController#tryDigTowardStuckTarget})
     * has actually found and mined something at any point during the current approach to {@link
     * #targetPos()}. On its own this says nothing about whether the companion is stuck - a target
     * that's simply far away but perfectly walkable never needs digging at all, and takes this whole
     * time without it. It's only meaningful together with {@link #everUnreachableThisApproach()}: a
     * companion that was genuinely found unreachable at some point *and* never managed to dig its way
     * out even once is a much more reliable "truly stuck" signal than either alone, or than any fixed
     * distance from the site - a live report was stuck this way barely 9 blocks from its own marker,
     * well inside a distance threshold that would otherwise have looked like ordinary digging.
     */
    public boolean stuckRecoveryDugThisApproach() {
        return this.stuckRecoveryDugThisApproach;
    }

    public void markStuckRecoveryDug() {
        this.stuckRecoveryDugThisApproach = true;
    }

    /**
     * Whether the current approach to {@link #targetPos()} has been found to have no walkable route
     * at all (see {@link CompanionMiningController#tick()}'s own {@code reachable} check) at any
     * point so far - see {@link #stuckRecoveryDugThisApproach()} for why this only means something
     * combined with that flag, not on its own. A long but perfectly healthy walk toward a genuinely
     * far target never sets this at all.
     */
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
