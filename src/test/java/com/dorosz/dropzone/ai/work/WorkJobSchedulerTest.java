package com.dorosz.dropzone.ai.work;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.entity.WorkJob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkJobSchedulerTest {
    private static final Set<WorkJob> ALL = Set.of(WorkJob.values());

    private static List<WorkJob> rank(Set<WorkJob> enabled, Map<WorkJob, Integer> tiers, Map<WorkJob, Long> lastServed) {
        return WorkJobScheduler.rank(
                enabled::contains,
                job -> tiers.getOrDefault(job, 3),
                job -> lastServed.getOrDefault(job, Long.MIN_VALUE)
        );
    }

    @Test
    void equalTiersAndServiceHistoryFallBackToTheFixedJobOrder() {
        List<WorkJob> ranked = rank(ALL, Map.of(), Map.of());

        assertEquals(List.of(WorkJob.values()), ranked, "equal tiers and service history should preserve the fixed job order");
        assertEquals(Optional.of(WorkJob.MINING), WorkJobScheduler.selectEligibleJob(ranked, job -> true));
    }

    @Test
    void disabledJobsAreNeverCandidates() {
        List<WorkJob> ranked = rank(Set.of(), Map.of(), Map.of());

        assertTrue(ranked.isEmpty());
        assertTrue(WorkJobScheduler.selectEligibleJob(ranked, job -> true).isEmpty());
    }

    @Test
    void returnsEmptyWhenNoCandidateHasWork() {
        List<WorkJob> ranked = rank(ALL, Map.of(), Map.of());

        assertTrue(WorkJobScheduler.selectEligibleJob(ranked, job -> false).isEmpty());
    }

    @Test
    void skipsHigherRankedJobsThatHaveNoWork() {
        List<WorkJob> ranked = rank(ALL, Map.of(), Map.of());
        Set<WorkJob> hasWork = Set.of(WorkJob.FARMING);

        assertEquals(Optional.of(WorkJob.FARMING), WorkJobScheduler.selectEligibleJob(ranked, hasWork::contains));
    }

    @Test
    void lowerTierNumberOutranksTheFixedJobOrder() {
        List<WorkJob> ranked = rank(ALL, Map.of(WorkJob.WOOD_CUTTING, 1), Map.of());

        assertEquals(WorkJob.WOOD_CUTTING, ranked.get(0), "a tier 1 job must rank ahead of tier 3 jobs listed before it");
        assertEquals(WorkJob.MINING, ranked.get(1), "the remaining tier 3 jobs keep the fixed job order");
    }

    @Test
    void withinATierTheLeastRecentlyServedJobRanksFirst() {
        Set<WorkJob> enabled = Set.of(WorkJob.MINING, WorkJob.FISHING, WorkJob.FARMING);
        Map<WorkJob, Long> lastServed = Map.of(WorkJob.MINING, 500L, WorkJob.FISHING, 100L);

        assertEquals(List.of(WorkJob.FARMING, WorkJob.FISHING, WorkJob.MINING), rank(enabled, Map.of(), lastServed),
                "never-served first, then oldest service, then the most recently served job");
    }

    @Test
    void serviceHistoryNeverPromotesAJobAcrossATierBoundary() {
        Set<WorkJob> enabled = Set.of(WorkJob.MINING, WorkJob.FISHING);
        Map<WorkJob, Long> lastServed = Map.of(WorkJob.MINING, 900L);

        assertEquals(WorkJob.MINING, rank(enabled, Map.of(WorkJob.MINING, 2), lastServed).get(0),
                "a recently served tier 2 job still outranks a never-served tier 3 job");
    }

    @Test
    void enabledSubsetKeepsTheFixedJobOrderAmongEqualJobs() {
        List<WorkJob> ranked = rank(Set.of(WorkJob.CRAFTING, WorkJob.COOKING, WorkJob.MINING), Map.of(), Map.of());

        assertEquals(List.of(WorkJob.MINING, WorkJob.COOKING, WorkJob.CRAFTING), ranked);
    }
}
