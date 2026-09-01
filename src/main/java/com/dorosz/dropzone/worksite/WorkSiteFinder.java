package com.dorosz.dropzone.worksite;

import java.util.Optional;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public final class WorkSiteFinder {
    private WorkSiteFinder() {}

    public static Optional<WorkSiteMarkerBlockEntity> findClaimableSite(
            CompanionEntity companion, ServerLevel level, WorkSiteJobType jobType, int radius
    ) {
        BlockPos origin = companion.blockPosition();
        double radiusSqr = (double) radius * radius;
        WorkSiteMarkerBlockEntity best = null;
        double bestDistSqr = Double.MAX_VALUE;

        for (BlockPos pos : WorkSiteRegistry.sitesIn(level.dimension())) {
            double distSqr = origin.distSqr(pos);
            if (distSqr > radiusSqr) {
                continue;
            }
            if (!(level.getBlockEntity(pos) instanceof WorkSiteMarkerBlockEntity site)) {
                continue;
            }
            if (site.category() != WorkJob.MINING || site.miningTask() != jobType) {
                continue;
            }
            // A complete site has already finished its entire job (digging, and for a Branch site
            // with a staircase, the build/patch phases too) - reclaiming and redoing it isn't just
            // wasted work, it's actively destructive once placement is involved (see
            // WorkSiteMarkerBlockEntity.isComplete for the loop this prevents).
            if (site.isComplete()) {
                continue;
            }
            if (site.isClaimed() && !site.isClaimedBy(companion)) {
                continue;
            }
            if (distSqr < bestDistSqr) {
                best = site;
                bestDistSqr = distSqr;
            }
        }
        return Optional.ofNullable(best);
    }
}
