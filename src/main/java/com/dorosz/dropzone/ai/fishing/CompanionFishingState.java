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

    private int caughtSinceDropOff;
    private boolean droppingOff;
    private int dropOffTicksElapsed;
    private long lastDropOffAttemptTick = Long.MIN_VALUE;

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

    public int caughtSinceDropOff() {
        return this.caughtSinceDropOff;
    }

    public void noteCatch(int items) {
        this.caughtSinceDropOff += Math.max(0, items);
    }

    public int catchStillHeld(int itemsInCargo) {
        this.caughtSinceDropOff = Math.min(this.caughtSinceDropOff, Math.max(0, itemsInCargo));
        return this.caughtSinceDropOff;
    }

    public boolean isDroppingOff() {
        return this.droppingOff;
    }

    public void beginDropOff() {
        this.droppingOff = true;
        this.dropOffTicksElapsed = 0;
        this.chestVisit.clear();
    }

    public void endDropOff(long now) {
        this.droppingOff = false;
        this.dropOffTicksElapsed = 0;
        this.lastDropOffAttemptTick = now;
    }

    public void cancelDropOff() {
        this.droppingOff = false;
        this.dropOffTicksElapsed = 0;
    }

    public int incrementDropOffTicks() {
        return ++this.dropOffTicksElapsed;
    }

    public long lastDropOffAttemptTick() {
        return this.lastDropOffAttemptTick;
    }

    public void markDropOffAttempt(long now) {
        this.lastDropOffAttemptTick = now;
    }

    public void reset() {
        this.clearActiveSite();
        this.clearTargetSpot();
        this.withdrawing = false;
        this.withdrawTicksElapsed = 0;
        this.lastWithdrawAttemptTick = Long.MIN_VALUE;
        this.caughtSinceDropOff = 0;
        this.droppingOff = false;
        this.dropOffTicksElapsed = 0;
        this.lastDropOffAttemptTick = Long.MIN_VALUE;
        this.chestVisit.clear();
    }
}
