package com.dorosz.dropzone.attachment;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.SignBlockEntity;

public final class WorkSiteMarkers {
    private WorkSiteMarkers() {}

    public static void assign(ServerLevel level, SignBlockEntity sign, BlockPos pos, WorkJob job, CompanionEntity companion) {
        WorkSiteMarkerData existing = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElse(null);
        WorkSiteMarkerData updated = existing == null
                ? WorkSiteMarkerData.create(job, companion.getUUID())
                : existing.withCompanion(companion.getUUID());
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), updated);
        sign.setChanged();

        detachPreviousMarker(level, companion, job);
        companion.setWorkSiteMarker(job, pos, level.dimension());
    }

    private static void detachPreviousMarker(ServerLevel level, CompanionEntity companion, WorkJob job) {
        BlockPos previousPos = companion.getWorkSiteMarkerPos(job).orElse(null);
        if (previousPos == null) {
            return;
        }
        if (!level.isAreaLoaded(previousPos, 0) || !(level.getBlockEntity(previousPos) instanceof SignBlockEntity previousSign)) {
            return;
        }
        WorkSiteMarkerData previousData = previousSign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElse(null);
        if (previousData == null || previousData.job() != job) {
            return;
        }
        previousSign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), previousData.withoutCompanion(companion.getUUID()));
        previousSign.setChanged();
    }
}
