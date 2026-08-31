package com.dorosz.dropzone.ai.mining;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;

public final class CompanionMiningState {
    private final FailedTargetTracker failedTargets = new FailedTargetTracker();

    @Nullable
    private BlockPos targetPos;
    private int approachTicks;

    @Nullable
    private BlockPos activeSitePos;

    @Nullable
    public BlockPos activeSitePos() {
        return this.activeSitePos;
    }

    public void setActiveSite(BlockPos pos) {
        this.activeSitePos = pos;
    }

    public void clearActiveSite() {
        this.activeSitePos = null;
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
