package com.dorosz.dropzone.ai.mining;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.Block;

public final class BranchBuildState {
    public enum Phase {
        DIGGING,
        BUILDING
    }

    private Phase phase = Phase.DIGGING;
    private int floorIndex;
    @Nullable
    private Block material;
    private boolean withdrawing;
    private int withdrawTicksElapsed;
    private long lastWithdrawAttemptTick = Long.MIN_VALUE;
    private int settingsVersion = -1;

    public int settingsVersion() {
        return this.settingsVersion;
    }

    public void resetForSettingsChange(int newVersion) {
        this.phase = Phase.DIGGING;
        this.floorIndex = 0;
        this.material = null;
        this.withdrawing = false;
        this.withdrawTicksElapsed = 0;
        this.lastWithdrawAttemptTick = Long.MIN_VALUE;
        this.settingsVersion = newVersion;
    }

    public Phase phase() {
        return this.phase;
    }

    public void setPhase(Phase phase) {
        this.phase = phase;
    }

    public int floorIndex() {
        return this.floorIndex;
    }

    public void setFloorIndex(int floorIndex) {
        this.floorIndex = floorIndex;
    }

    @Nullable
    public Block material() {
        return this.material;
    }

    public void setMaterial(Block material) {
        this.material = material;
    }

    public boolean isWithdrawing() {
        return this.withdrawing;
    }

    public void setWithdrawing(boolean withdrawing) {
        this.withdrawing = withdrawing;
        this.withdrawTicksElapsed = 0;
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
}
