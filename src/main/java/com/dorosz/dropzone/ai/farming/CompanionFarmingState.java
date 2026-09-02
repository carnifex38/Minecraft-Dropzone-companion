package com.dorosz.dropzone.ai.farming;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;

public final class CompanionFarmingState {
    public enum Action {
        TILL,
        PLANT,
        HARVEST
    }

    private final FarmingFailedTargetTracker failedTargets = new FarmingFailedTargetTracker();

    @Nullable
    private BlockPos targetPos;
    @Nullable
    private Action action;
    private int approachTicks;

    @Nullable
    private BlockPos activeSitePos;

    private boolean withdrawing;
    private int withdrawTicksElapsed;
    private long lastWithdrawAttemptTick = Long.MIN_VALUE;
    private int chestOpenedAtTick = -1;

    @Nullable
    public BlockPos targetPos() {
        return this.targetPos;
    }

    @Nullable
    public Action action() {
        return this.action;
    }

    public void setTarget(BlockPos pos, Action action) {
        this.targetPos = pos;
        this.action = action;
        this.approachTicks = 0;
    }

    public void clearTarget() {
        this.targetPos = null;
        this.action = null;
        this.approachTicks = 0;
    }

    public int incrementApproachTicks() {
        return ++this.approachTicks;
    }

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

    public FarmingFailedTargetTracker failedTargets() {
        return this.failedTargets;
    }

    public boolean isWithdrawing() {
        return this.withdrawing;
    }

    public void setWithdrawing(boolean withdrawing) {
        this.withdrawing = withdrawing;
        this.withdrawTicksElapsed = 0;
        this.chestOpenedAtTick = -1;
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

    public int chestOpenedAtTick() {
        return this.chestOpenedAtTick;
    }

    public void setChestOpenedAtTick(int tick) {
        this.chestOpenedAtTick = tick;
    }

    public void reset() {
        this.clearTarget();
        this.clearActiveSite();
        this.failedTargets.clear();
        this.withdrawing = false;
        this.withdrawTicksElapsed = 0;
        this.lastWithdrawAttemptTick = Long.MIN_VALUE;
        this.chestOpenedAtTick = -1;
    }
}
