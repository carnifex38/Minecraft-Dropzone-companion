package com.dorosz.dropzone.worksite;

import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkSiteJobType;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class WorkSiteMarkerBlockEntity extends BlockEntity {
    public static final int CLAIM_TIMEOUT_TICKS = 6000;

    private WorkSiteJobType jobType = WorkSiteJobType.TUNNEL;

    @Nullable
    private UUID claimedBy;
    private long claimedAtTick;

    public WorkSiteMarkerBlockEntity(BlockPos pos, BlockState state) {
        super(ModWorkSiteBlockEntities.WORK_SITE_MARKER.get(), pos, state);
    }

    public WorkSiteJobType jobType() {
        return this.jobType;
    }

    public void cycleJobType() {
        WorkSiteJobType[] values = WorkSiteJobType.values();
        this.jobType = values[(this.jobType.ordinal() + 1) % values.length];
        this.setChanged();
    }

    @Nullable
    public UUID claimedBy() {
        return this.claimedBy;
    }

    public boolean isClaimed() {
        return this.claimedBy != null && !this.isClaimStale(this.currentGameTime());
    }

    public boolean isClaimedBy(CompanionEntity companion) {
        return this.claimedBy != null && this.claimedBy.equals(companion.getUUID());
    }

    public boolean tryClaim(CompanionEntity companion) {
        return this.tryClaim(companion, this.currentGameTime());
    }

    public boolean tryClaim(CompanionEntity companion, long currentTick) {
        if (this.claimedBy != null && !this.claimedBy.equals(companion.getUUID()) && !this.isClaimStale(currentTick)) {
            return false;
        }
        this.claimedBy = companion.getUUID();
        this.claimedAtTick = currentTick;
        this.setChanged();
        return true;
    }

    public void renewClaim(CompanionEntity companion) {
        this.renewClaim(companion, this.currentGameTime());
    }

    public void renewClaim(CompanionEntity companion, long currentTick) {
        if (companion.getUUID().equals(this.claimedBy)) {
            this.claimedAtTick = currentTick;
            this.setChanged();
        }
    }

    public void release(CompanionEntity companion) {
        if (companion.getUUID().equals(this.claimedBy)) {
            this.claimedBy = null;
            this.setChanged();
        }
    }

    boolean isClaimStale(long currentTick) {
        return this.claimedBy != null && currentTick - this.claimedAtTick > CLAIM_TIMEOUT_TICKS;
    }

    private long currentGameTime() {
        return this.level != null ? this.level.getGameTime() : 0L;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel) {
            WorkSiteRegistry.register(serverLevel.dimension(), this.worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (this.level instanceof ServerLevel serverLevel) {
            WorkSiteRegistry.unregister(serverLevel.dimension(), this.worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level instanceof ServerLevel serverLevel) {
            WorkSiteRegistry.unregister(serverLevel.dimension(), this.worldPosition);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("JobType", this.jobType.name());
        if (this.claimedBy != null) {
            tag.putUUID("ClaimedBy", this.claimedBy);
            tag.putLong("ClaimedAtTick", this.claimedAtTick);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        try {
            this.jobType = WorkSiteJobType.valueOf(tag.getString("JobType"));
        } catch (IllegalArgumentException ignored) {
            this.jobType = WorkSiteJobType.TUNNEL;
        }
        this.claimedBy = tag.hasUUID("ClaimedBy") ? tag.getUUID("ClaimedBy") : null;
        this.claimedAtTick = tag.getLong("ClaimedAtTick");
    }
}
