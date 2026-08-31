package com.dorosz.dropzone.ai.mining;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.WorkSiteJobType;

import net.minecraft.core.BlockPos;

public final class CompanionMiningState {
    private final FailedTargetTracker failedTargets = new FailedTargetTracker();

    @Nullable
    private BlockPos targetPos;
    private int approachTicks;

    @Nullable
    private BlockPos activeSitePos;
    @Nullable
    private WorkSiteJobType activeSiteTask;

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
        this.failedTargets.clear();
    }

    @Nullable
    public BlockPos targetPos() {
        return this.targetPos;
    }

    public void setTarget(BlockPos pos) {
        this.targetPos = pos;
        this.approachTicks = 0;
    }

    public void clearTarget() {
        this.targetPos = null;
        this.approachTicks = 0;
    }

    public int incrementApproachTicks() {
        return ++this.approachTicks;
    }

    public FailedTargetTracker failedTargets() {
        return this.failedTargets;
    }

    public void reset() {
        this.clearTarget();
        this.clearActiveSite();
    }
}
