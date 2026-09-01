package com.dorosz.dropzone.ai.mining;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.Block;

public final class QuarryDigState {
    public enum Phase {
        DIGGING,
        BUILDING
    }

    public enum Trip {
        NONE,
        WITHDRAWING,
        DEPOSITING
    }

    private Phase phase = Phase.DIGGING;
    private int layerIndex;
    @Nullable
    private Block material;
    private Trip trip = Trip.NONE;
    private int tripTicksElapsed;
    private long lastWithdrawAttemptTick = Long.MIN_VALUE;
    private long lastDepositAttemptTick = Long.MIN_VALUE;
    private int settingsVersion = -1;

    public int settingsVersion() {
        return this.settingsVersion;
    }

    public void resetForSettingsChange(int newVersion) {
        this.phase = Phase.DIGGING;
        this.layerIndex = 0;
        this.material = null;
        this.trip = Trip.NONE;
        this.tripTicksElapsed = 0;
        this.lastWithdrawAttemptTick = Long.MIN_VALUE;
        this.lastDepositAttemptTick = Long.MIN_VALUE;
        this.settingsVersion = newVersion;
    }

    public Phase phase() {
        return this.phase;
    }

    public void setPhase(Phase phase) {
        this.phase = phase;
    }

    public int layerIndex() {
        return this.layerIndex;
    }

    public void setLayerIndex(int layerIndex) {
        this.layerIndex = layerIndex;
    }

    @Nullable
    public Block material() {
        return this.material;
    }

    public void setMaterial(Block material) {
        this.material = material;
    }

    public Trip trip() {
        return this.trip;
    }

    public void setTrip(Trip trip) {
        this.trip = trip;
        this.tripTicksElapsed = 0;
    }

    public int incrementTripTicks() {
        return ++this.tripTicksElapsed;
    }

    public long lastWithdrawAttemptTick() {
        return this.lastWithdrawAttemptTick;
    }

    public void setLastWithdrawAttemptTick(long tick) {
        this.lastWithdrawAttemptTick = tick;
    }

    public long lastDepositAttemptTick() {
        return this.lastDepositAttemptTick;
    }

    public void setLastDepositAttemptTick(long tick) {
        this.lastDepositAttemptTick = tick;
    }
}
