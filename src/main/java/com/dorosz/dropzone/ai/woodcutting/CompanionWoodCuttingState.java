package com.dorosz.dropzone.ai.woodcutting;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.work.FailedPositions;
import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class CompanionWoodCuttingState {
    private final FailedPositions failedTargets = new FailedPositions();

    @Nullable
    private BlockPos targetPos;
    private int approachTicks;

    private final Deque<BlockPos> fellingQueue = new ArrayDeque<>();
    private final List<BlockPos> replantPositions = new ArrayList<>();
    @Nullable
    private Block treeSpecies;

    @Nullable
    private BlockPos activeSitePos;

    private boolean withdrawing;
    private int withdrawTicksElapsed;
    private long lastWithdrawAttemptTick = Long.MIN_VALUE;
    @Nullable
    private Item pendingSaplingItem;
    private final ChestVisit chestVisit = new ChestVisit();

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

    public int approachTicks() {
        return this.approachTicks;
    }

    public int incrementApproachTicks() {
        return ++this.approachTicks;
    }

    public boolean isFelling() {
        return !this.fellingQueue.isEmpty();
    }

    public void beginFelling(Block species, List<BlockPos> logsBottomUp, List<BlockPos> groundedBases) {
        this.treeSpecies = species;
        this.fellingQueue.clear();
        this.fellingQueue.addAll(logsBottomUp);
        this.replantPositions.clear();
        this.replantPositions.addAll(groundedBases);
        this.targetPos = this.fellingQueue.peekFirst();
        this.approachTicks = 0;
    }

    @Nullable
    public BlockPos pollNextLog() {
        BlockPos next = this.fellingQueue.pollFirst();
        this.targetPos = this.fellingQueue.peekFirst();
        return next;
    }

    public List<BlockPos> replantPositions() {
        return this.replantPositions;
    }

    @Nullable
    public Block treeSpecies() {
        return this.treeSpecies;
    }

    public void clearFelling() {
        this.fellingQueue.clear();
        this.replantPositions.clear();
        this.treeSpecies = null;
        this.clearTarget();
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

    public boolean isWithdrawing() {
        return this.withdrawing;
    }

    @Nullable
    public Item pendingSaplingItem() {
        return this.pendingSaplingItem;
    }

    public void beginWithdraw(Item saplingItem) {
        this.withdrawing = true;
        this.pendingSaplingItem = saplingItem;
        this.withdrawTicksElapsed = 0;
        this.chestVisit.clear();
    }

    public void endWithdraw() {
        this.withdrawing = false;
        this.pendingSaplingItem = null;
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

    public FailedPositions failedTargets() {
        return this.failedTargets;
    }

    public void reset() {
        this.clearFelling();
        this.clearActiveSite();
        this.failedTargets.clear();
        this.endWithdraw();
        this.lastWithdrawAttemptTick = Long.MIN_VALUE;
    }
}
