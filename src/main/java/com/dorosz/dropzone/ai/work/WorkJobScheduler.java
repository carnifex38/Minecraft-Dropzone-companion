package com.dorosz.dropzone.ai.work;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import com.dorosz.dropzone.entity.WorkJob;

public final class WorkJobScheduler {
    private WorkJobScheduler() {}

    public static Optional<WorkJob> selectEligibleJob(
            List<WorkJob> order, Predicate<WorkJob> enabled, Predicate<WorkJob> domainReady
    ) {
        for (WorkJob job : order) {
            if (enabled.test(job) && domainReady.test(job)) {
                return Optional.of(job);
            }
        }
        return Optional.empty();
    }
}
