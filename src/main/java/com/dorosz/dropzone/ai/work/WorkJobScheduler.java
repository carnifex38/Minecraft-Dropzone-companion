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

    private record RankedJob(WorkJob job, int tier, long lastServedTick) {}

    public static List<WorkJob> rank(Predicate<WorkJob> enabled, ToIntFunction<WorkJob> tier, ToLongFunction<WorkJob> lastServedTick) {
        List<RankedJob> ranked = new ArrayList<>();
        for (WorkJob job : WorkJob.values()) {
            if (enabled.test(job)) {
                ranked.add(new RankedJob(job, tier.applyAsInt(job), lastServedTick.applyAsLong(job)));
            }
        }
        ranked.sort(Comparator.comparingInt(RankedJob::tier)
                .thenComparingLong(RankedJob::lastServedTick)
                .thenComparingInt(candidate -> candidate.job().ordinal()));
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
