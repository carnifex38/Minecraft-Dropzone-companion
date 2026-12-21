package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public final class WorkSiteFinder {
    private WorkSiteFinder() {}

    private record Candidate(WorkSiteMarkerBlockEntity site, double distSqr) {}

    public static Optional<WorkSiteMarkerBlockEntity> findClaimableSite(
            CompanionEntity companion, ServerLevel level, WorkJob category, @Nullable WorkSiteJobType jobType, int radius
    ) {
        List<WorkSiteMarkerBlockEntity> sites = claimableSites(companion, level, category, jobType, radius);
        return sites.isEmpty() ? Optional.empty() : Optional.of(sites.get(0));
    }

    public static List<WorkSiteMarkerBlockEntity> claimableSites(
            CompanionEntity companion, ServerLevel level, WorkJob category, @Nullable WorkSiteJobType jobType, int radius
    ) {
        return sitesNear(level, companion.blockPosition(), radius, site -> !site.isStorehouse()
                && site.category() == category
                && (jobType == null || site.miningTask() == jobType)
                && site.isOpenForWork()
                && !site.isComplete()
                && (!site.isClaimed() || site.isClaimedBy(companion)));
    }

    public static List<WorkSiteMarkerBlockEntity> sitesNear(ServerLevel level, BlockPos origin, int radius, Predicate<WorkSiteMarkerBlockEntity> filter) {
        double radiusSqr = (double) radius * radius;
        List<Candidate> candidates = new ArrayList<>();
        for (BlockPos pos : WorkSiteRegistry.sitesIn(level.dimension())) {
            double distSqr = origin.distSqr(pos);
            if (distSqr > radiusSqr || !level.isAreaLoaded(pos, 0)) {
                continue;
            }
            if (level.getBlockEntity(pos) instanceof WorkSiteMarkerBlockEntity site && filter.test(site)) {
                candidates.add(new Candidate(site, distSqr));
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::distSqr));
        List<WorkSiteMarkerBlockEntity> sites = new ArrayList<>(candidates.size());
        for (Candidate candidate : candidates) {
            sites.add(candidate.site());
        }
        return sites;
    }
}
