package com.dorosz.dropzone.ai.work;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;

import com.dorosz.dropzone.entity.WorkJob;

public final class WorkJobScheduler {
    private WorkJobScheduler() {}

    private record RankedJob(WorkJob job, int tier, long lastServedTick, int orderIndex) {}

    public static List<WorkJob> rank(
            List<WorkJob> order, Predicate<WorkJob> enabled, ToIntFunction<WorkJob> tier, ToLongFunction<WorkJob> lastServedTick
    ) {
        List<RankedJob> ranked = new ArrayList<>();
        for (int index = 0; index < order.size(); index++) {
            WorkJob job = order.get(index);
            if (enabled.test(job)) {
                ranked.add(new RankedJob(job, tier.applyAsInt(job), lastServedTick.applyAsLong(job), index));
            }
        }
        ranked.sort(Comparator.comparingInt(RankedJob::tier)
                .thenComparingLong(RankedJob::lastServedTick)
                .thenComparingInt(RankedJob::orderIndex));
        List<WorkJob> jobs = new ArrayList<>(ranked.size());
        for (RankedJob candidate : ranked) {
            jobs.add(candidate.job());
        }
        return jobs;
    }

    public static Optional<WorkJob> selectEligibleJob(List<WorkJob> rankedCandidates, Predicate<WorkJob> hasWork) {
        for (WorkJob job : rankedCandidates) {
            if (hasWork.test(job)) {
                return Optional.of(job);
            }
        }
        return Optional.empty();
    }
}
