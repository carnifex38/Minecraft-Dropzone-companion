package com.dorosz.dropzone.ai.fishing;

import javax.annotation.Nullable;

import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.core.BlockPos;

public final class CompanionFishingState {
    @Nullable
    private BlockPos activeSitePos;

    @Nullable
    private BlockPos targetSpot;
    @Nullable
    private BlockPos standPos;
    private int approachTicks;

    private boolean withdrawing;
    private int withdrawTicksElapsed;
    private long lastWithdrawAttemptTick = Long.MIN_VALUE;
    private final ChestVisit chestVisit = new ChestVisit();

    @Nullable
    public BlockPos activeSitePos() {
        return this.activeSitePos;
    }

    public void setActiveSite(BlockPos pos) {
        this.activeSitePos = pos;
    }

    public void clearActiveSite() {
        this.activeSitePos = null;
    }

    @Nullable
    public BlockPos targetSpot() {
        return this.targetSpot;
    }

    @Nullable
    public BlockPos standPos() {
        return this.standPos;
    }

    public void setTarget(BlockPos spot, BlockPos standPos) {
        this.targetSpot = spot;
        this.standPos = standPos;
        this.approachTicks = 0;
    }

    public void clearTargetSpot() {
        this.targetSpot = null;
        this.standPos = null;
        this.approachTicks = 0;
    }

    public int incrementApproachTicks() {
        return ++this.approachTicks;
    }

    public boolean isWithdrawing() {
        return this.withdrawing;
    }

    public void setWithdrawing(boolean withdrawing) {
        this.withdrawing = withdrawing;
        this.withdrawTicksElapsed = 0;
        this.chestVisit.clear();
    }

    public int incrementWithdrawTicks() {
        return ++this.withdrawTicksElapsed;
    }

    public long lastWithdrawAttemptTick() {
        return this.lastWithdrawAttemptTick;
    }

    public void setLastWithdrawAttemptTick(long tick) {
        this.lastWithdrawAttemptTick = tick;
    }

    public ChestVisit chestVisit() {
        return this.chestVisit;
    }

    public void reset() {
        this.clearActiveSite();
        this.clearTargetSpot();
        this.withdrawing = false;
        this.withdrawTicksElapsed = 0;
        this.lastWithdrawAttemptTick = Long.MIN_VALUE;
        this.chestVisit.clear();
    }
}
