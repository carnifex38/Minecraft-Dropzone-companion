package com.dorosz.dropzone.ai.mining;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.Block;

public final class QuarryDigState {
    public enum Trip {
        NONE,
        WITHDRAWING,
        DEPOSITING
    }

    private DigBuildPhase phase;
    private int layerIndex;
    @Nullable
    private Block material;
    private Trip trip;
    private int tripTicksElapsed;
    private long lastWithdrawAttemptTick;
    private long lastDepositAttemptTick;
    private int chestOpenedAtTick = -1;
    private int settingsVersion = -1;

    public QuarryDigState() {
        this.resetFields();
    }

    public int settingsVersion() {
        return this.settingsVersion;
    }

    public void resetForSettingsChange(int newVersion) {
        this.resetFields();
        this.settingsVersion = newVersion;
    }

    private void resetFields() {
        this.phase = DigBuildPhase.DIGGING;
        this.layerIndex = 0;
        this.material = null;
        this.trip = Trip.NONE;
        this.tripTicksElapsed = 0;
        this.lastWithdrawAttemptTick = Long.MIN_VALUE;
        this.lastDepositAttemptTick = Long.MIN_VALUE;
        this.chestOpenedAtTick = -1;
    }

    public DigBuildPhase phase() {
        return this.phase;
    }

    public void setPhase(DigBuildPhase phase) {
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
        this.chestOpenedAtTick = -1;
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

    public int chestOpenedAtTick() {
        return this.chestOpenedAtTick;
    }

    public void setChestOpenedAtTick(int tick) {
        this.chestOpenedAtTick = tick;
    }
}
