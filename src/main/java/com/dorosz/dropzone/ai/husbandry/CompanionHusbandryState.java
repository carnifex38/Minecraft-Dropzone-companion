package com.dorosz.dropzone.ai.husbandry;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.work.RecentFailures;
import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;

public final class CompanionHusbandryState {
    public enum Action {
        MILK,
        SHEAR,
        COLLECT_EGG,
        FORCE_LAY,
        BREED,
        SLAUGHTER
    }

    private final RecentFailures<UUID> failedTargets = new RecentFailures<>();

    @Nullable
    private BlockPos activeSitePos;

    @Nullable
    private UUID targetEntityUuid;
    @Nullable
    private Action action;
    private int approachTicks;
    private int handsOnTicks;

    @Nullable
    private BlockPos pendingDropsPos;
    private int dropsTravelTicks;
    private int dropsSettleTicks;

    private boolean withdrawing;
    private int withdrawTicksElapsed;
    private long lastWithdrawAttemptTick = Long.MIN_VALUE;
    private final Map<Item, Long> lastTickStorageHadNone = new HashMap<>();
    private final ChestVisit chestVisit = new ChestVisit();

    private long lastSlaughterConsiderationTick = Long.MIN_VALUE;
    private long lastCargoDepositCheckTick = Long.MIN_VALUE;
    private long reachabilityProbesPerformed;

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
    public UUID targetEntityUuid() {
        return this.targetEntityUuid;
    }

    @Nullable
    public Action action() {
        return this.action;
    }

    public void setTarget(UUID entityUuid, Action action) {
        this.targetEntityUuid = entityUuid;
        this.action = action;
        this.approachTicks = 0;
        this.handsOnTicks = 0;
    }

    public void clearTarget() {
        this.targetEntityUuid = null;
        this.action = null;
        this.approachTicks = 0;
        this.handsOnTicks = 0;
    }

    public boolean isWorkingTheTarget() {
        return this.handsOnTicks > 0;
    }

    public int incrementHandsOnTicks() {
        return ++this.handsOnTicks;
    }

    public int incrementApproachTicks() {
        return ++this.approachTicks;
    }

    @Nullable
    public BlockPos pendingDropsPos() {
        return this.pendingDropsPos;
    }

    public void setPendingDropsPos(BlockPos pos) {
        this.pendingDropsPos = pos;
        this.dropsTravelTicks = 0;
        this.dropsSettleTicks = 0;
    }

    public void clearPendingDrops() {
        this.pendingDropsPos = null;
        this.dropsTravelTicks = 0;
        this.dropsSettleTicks = 0;
    }

    public int incrementDropsTravelTicks() {
        return ++this.dropsTravelTicks;
    }

    public int incrementDropsSettleTicks() {
        return ++this.dropsSettleTicks;
    }

    public RecentFailures<UUID> failedTargets() {
        return this.failedTargets;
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

    public long lastTickStorageHadNone(Item item) {
        return this.lastTickStorageHadNone.getOrDefault(item, Long.MIN_VALUE);
    }

    public void markStorageHadNone(Item item, long tick) {
        this.lastTickStorageHadNone.put(item, tick);
    }

    public ChestVisit chestVisit() {
        return this.chestVisit;
    }

    public long lastSlaughterConsiderationTick() {
        return this.lastSlaughterConsiderationTick;
    }

    public void markSlaughterConsidered(long tick) {
        this.lastSlaughterConsiderationTick = tick;
    }

    public long lastCargoDepositCheckTick() {
        return this.lastCargoDepositCheckTick;
    }

    public void markCargoDepositChecked(long tick) {
        this.lastCargoDepositCheckTick = tick;
    }

    public long reachabilityProbesPerformed() {
        return this.reachabilityProbesPerformed;
    }

    public void recordReachabilityProbe() {
        this.reachabilityProbesPerformed++;
    }

    public void reset() {
        this.clearTarget();
        this.clearActiveSite();
        this.clearPendingDrops();
        this.failedTargets.clear();
        this.withdrawing = false;
        this.withdrawTicksElapsed = 0;
        this.lastWithdrawAttemptTick = Long.MIN_VALUE;
        this.lastTickStorageHadNone.clear();
        this.chestVisit.clear();
        this.lastSlaughterConsiderationTick = Long.MIN_VALUE;
        this.lastCargoDepositCheckTick = Long.MIN_VALUE;
    }
}
