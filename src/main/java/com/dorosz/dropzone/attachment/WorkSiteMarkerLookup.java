package com.dorosz.dropzone.attachment;

import java.util.Optional;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.SignBlockEntity;

public final class WorkSiteMarkerLookup {
    private WorkSiteMarkerLookup() {}

    public static Optional<WorkSiteMarkerData> resolve(CompanionEntity companion, WorkJob job) {
        return resolveHandle(companion, job).map(Handle::data);
    }

    public static Optional<Handle> resolveHandle(CompanionEntity companion, WorkJob job) {
        Optional<BlockPos> markerPos = companion.getWorkSiteMarkerPos(job);
        if (markerPos.isEmpty()) {
            return Optional.empty();
        }
        ResourceKey<Level> markerDimension = companion.getWorkSiteMarkerDimension(job);
        if (markerDimension == null || !companion.level().dimension().equals(markerDimension)) {
            return Optional.empty();
        }
        Level level = companion.level();
        BlockPos pos = markerPos.get();
        if (!level.isAreaLoaded(pos, 0)) {
            return Optional.empty();
        }
        if (!(level.getBlockEntity(pos) instanceof SignBlockEntity sign)) {
            return Optional.empty();
        }
        WorkSiteMarkerData data = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElse(null);
        if (data == null || data.job() != job) {
            return Optional.empty();
        }
        return Optional.of(new Handle(sign, data));
    }

    public record Handle(SignBlockEntity sign, WorkSiteMarkerData data) {
        public void save(WorkSiteMarkerData updated) {
            this.sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), updated);
            this.sign.setChanged();
        }
    }
}
