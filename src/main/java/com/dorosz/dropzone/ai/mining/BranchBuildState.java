package com.dorosz.dropzone.ai.mining;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.Block;

/**
 * Tracks a claimed multi-floor Branch site's progress digging and building one floor at a time.
 * Per an explicit design decision, the staircase's own 3x3 footprint is the *only* place a floor is
 * ever dug through - there is no separate connector - so a floor's shaft/branches are dug, then
 * that floor's own staircase segment is built immediately (the companion walks down through what
 * it just built to reach the next floor), before the next floor's shaft is ever touched. {@code
 * floorIndex} tracks which floor's dig-or-build step is currently active; {@code phase} tracks
 * which of the two it is. Lives on {@link CompanionMiningState}, created the moment a multi-floor
 * site is claimed and cleared (like everything else tied to a claim) by
 * {@link CompanionMiningState#clearActiveSite()} - never persisted, since a restart mid-build
 * simply re-derives everything from world state on the next tick, exactly like a mid-dig restart
 * already does.
 */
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
