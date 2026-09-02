package com.dorosz.dropzone.ai.woodcutting;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;

public final class CompanionWoodCuttingState {
    private final WoodCuttingFailedTargetTracker failedTargets = new WoodCuttingFailedTargetTracker();

    @Nullable
    private BlockPos targetPos;
    private boolean continuingTrunk;
    private int approachTicks;

    @Nullable
    private BlockPos trunkBasePos;
    @Nullable
    private Block trunkSpecies;

    @Nullable
    private BlockPos activeSitePos;

    @Nullable
    public BlockPos targetPos() {
        return this.targetPos;
    }

    public boolean isContinuingTrunk() {
        return this.continuingTrunk;
    }

    public void setTarget(BlockPos pos) {
        this.targetPos = pos;
        this.continuingTrunk = false;
        this.approachTicks = 0;
    }

    public void setTrunkTarget(BlockPos pos) {
        this.targetPos = pos;
        this.continuingTrunk = true;
        this.approachTicks = 0;
    }

    public void clearTarget() {
        this.targetPos = null;
        this.continuingTrunk = false;
        this.approachTicks = 0;
    }

    public int incrementApproachTicks() {
        return ++this.approachTicks;
    }

    public void beginTrunk(BlockPos basePos, Block species) {
        this.trunkBasePos = basePos;
        this.trunkSpecies = species;
    }

    @Nullable
    public BlockPos trunkBasePos() {
        return this.trunkBasePos;
    }

    @Nullable
    public Block trunkSpecies() {
        return this.trunkSpecies;
    }

    public void clearTrunk() {
        this.trunkBasePos = null;
        this.trunkSpecies = null;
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

    public WoodCuttingFailedTargetTracker failedTargets() {
        return this.failedTargets;
    }

    public void reset() {
        this.clearTarget();
        this.clearTrunk();
        this.clearActiveSite();
        this.failedTargets.clear();
    }
}
