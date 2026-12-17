package com.dorosz.dropzone.ai.farming;

import java.util.LinkedHashMap;
import java.util.Map;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.work.FailedPositions;
import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;

public final class CompanionFarmingState {
    public enum Action {
        TILL,
        PLANT,
        HARVEST
    }

    private final FailedPositions failedTargets = new FailedPositions();

    @Nullable
    private BlockPos targetPos;
    @Nullable
    private Action action;
    private int approachTicks;

    @Nullable
    private BlockPos activeSitePos;

    private boolean withdrawing;
    private final Map<Item, Integer> withdrawNeeds = new LinkedHashMap<>();
    private int withdrawRequested;
    private int withdrawTicksElapsed;
    private long lastWithdrawAttemptTick = Long.MIN_VALUE;
    private final ChestVisit chestVisit = new ChestVisit();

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

    public FailedPositions failedTargets() {
        return this.failedTargets;
    }

    public boolean isWithdrawing() {
        return this.withdrawing;
    }

    public void beginWithdrawing(Map<Item, Integer> needs) {
        this.withdrawNeeds.clear();
        this.withdrawNeeds.putAll(needs);
        this.withdrawRequested = needs.values().stream().mapToInt(Integer::intValue).sum();
        this.withdrawing = true;
        this.withdrawTicksElapsed = 0;
        this.chestVisit.clear();
    }

    public void endWithdrawing() {
        this.withdrawing = false;
        this.withdrawNeeds.clear();
        this.withdrawRequested = 0;
        this.withdrawTicksElapsed = 0;
        this.chestVisit.clear();
    }

    public Map<Item, Integer> withdrawNeeds() {
        return this.withdrawNeeds;
    }

    public boolean withdrewNothing() {
        return this.withdrawNeeds.values().stream().mapToInt(Integer::intValue).sum() >= this.withdrawRequested;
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
        this.clearTarget();
        this.clearActiveSite();
        this.failedTargets.clear();
        this.endWithdrawing();
        this.lastWithdrawAttemptTick = Long.MIN_VALUE;
        this.chestVisit.clear();
    }
}
