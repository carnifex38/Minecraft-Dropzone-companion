package com.dorosz.dropzone.worksite;

import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class WorkSiteMarkerBlockEntity extends BlockEntity {
    public static final int CLAIM_TIMEOUT_TICKS = 6000;
    public static final WorkJob[] SITE_CATEGORIES = {WorkJob.MINING, WorkJob.WOOD_CUTTING, WorkJob.FARMING, WorkJob.HUSBANDRY};

    private WorkJob category = WorkJob.MINING;
    private WorkSiteJobType miningTask = WorkSiteJobType.TUNNEL;

    @Nullable
    private UUID placedBy;

    @Nullable
    private UUID claimedBy;
    @Nullable
    private String claimedByName;
    private long claimedAtTick;

    public WorkSiteMarkerBlockEntity(BlockPos pos, BlockState state) {
        super(ModWorkSiteBlockEntities.WORK_SITE_MARKER.get(), pos, state);
    }

    public WorkJob category() {
        return this.category;
    }

    public void cycleCategory() {
        int index = indexOfCategory(this.category);
        this.category = SITE_CATEGORIES[(index + 1) % SITE_CATEGORIES.length];
        this.syncToClients();
    }

    public void setCategory(WorkJob category) {
        if (isValidCategory(category)) {
            this.category = category;
            this.syncToClients();
        }
    }

    private static int indexOfCategory(WorkJob category) {
        for (int i = 0; i < SITE_CATEGORIES.length; i++) {
            if (SITE_CATEGORIES[i] == category) {
                return i;
            }
        }
        return 0;
    }

    private static boolean isValidCategory(WorkJob category) {
        for (WorkJob candidate : SITE_CATEGORIES) {
            if (candidate == category) {
                return true;
            }
        }
        return false;
    }

    public WorkSiteJobType miningTask() {
        return this.miningTask;
    }

    public void cycleMiningTask() {
        WorkSiteJobType[] values = WorkSiteJobType.values();
        this.miningTask = values[(this.miningTask.ordinal() + 1) % values.length];
        this.syncToClients();
    }

    public void setMiningTask(WorkSiteJobType miningTask) {
        this.miningTask = miningTask;
        this.syncToClients();
    }

    @Nullable
    public UUID placedBy() {
        return this.placedBy;
    }

    public void setPlacedBy(@Nullable UUID placedBy) {
        this.placedBy = placedBy;
        this.setChanged();
    }

    public boolean isPlacedBy(Player player) {
        return this.placedBy == null || this.placedBy.equals(player.getUUID());
    }

    @Nullable
    public UUID claimedBy() {
        return this.claimedBy;
    }

    @Nullable
    public String claimedByName() {
        return this.claimedByName;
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
        this.claimedByName = companion.getName().getString();
        this.claimedAtTick = currentTick;
        this.syncToClients();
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
            this.clearClaim();
        }
    }

    public void forceReleaseClaim() {
        this.clearClaim();
    }

    private void clearClaim() {
        this.claimedBy = null;
        this.claimedByName = null;
        this.syncToClients();
    }

    boolean isClaimStale(long currentTick) {
        return this.claimedBy != null && currentTick - this.claimedAtTick > CLAIM_TIMEOUT_TICKS;
    }

    private long currentGameTime() {
        return this.level != null ? this.level.getGameTime() : 0L;
    }

    private void syncToClients() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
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
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Category", this.category.name());
        tag.putString("MiningTask", this.miningTask.name());
        if (this.placedBy != null) {
            tag.putUUID("PlacedBy", this.placedBy);
        }
        if (this.claimedBy != null) {
            tag.putUUID("ClaimedBy", this.claimedBy);
            tag.putLong("ClaimedAtTick", this.claimedAtTick);
            if (this.claimedByName != null) {
                tag.putString("ClaimedByName", this.claimedByName);
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        try {
            WorkJob loaded = WorkJob.valueOf(tag.getString("Category"));
            this.category = isValidCategory(loaded) ? loaded : WorkJob.MINING;
        } catch (IllegalArgumentException ignored) {
            this.category = WorkJob.MINING;
        }
        try {
            this.miningTask = WorkSiteJobType.valueOf(tag.getString("MiningTask"));
        } catch (IllegalArgumentException ignored) {
            this.miningTask = WorkSiteJobType.TUNNEL;
        }
        this.placedBy = tag.hasUUID("PlacedBy") ? tag.getUUID("PlacedBy") : null;
        this.claimedBy = tag.hasUUID("ClaimedBy") ? tag.getUUID("ClaimedBy") : null;
        this.claimedAtTick = tag.getLong("ClaimedAtTick");
        this.claimedByName = tag.contains("ClaimedByName") ? tag.getString("ClaimedByName") : null;
    }
}
