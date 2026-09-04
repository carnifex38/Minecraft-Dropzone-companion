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
    private static final List<WorkJob> DEFAULT_ORDER = List.of(WorkJob.values());

    private static List<WorkJob> rankAllEnabled(List<WorkJob> order, Map<WorkJob, Integer> tiers, Map<WorkJob, Long> lastServed) {
        return WorkJobScheduler.rank(
                order,
                job -> true,
                job -> tiers.getOrDefault(job, 3),
                job -> lastServed.getOrDefault(job, Long.MIN_VALUE)
        );
    }

    @Test
    void picksFirstEnabledAndReadyJobInOrderWhenTiersAndServiceAreEqual() {
        List<WorkJob> ranked = rankAllEnabled(DEFAULT_ORDER, Map.of(), Map.of());

        assertEquals(DEFAULT_ORDER, ranked, "equal tiers and service history should preserve the player's order");
        assertEquals(Optional.of(WorkJob.MINING), WorkJobScheduler.selectEligibleJob(ranked, job -> true));
    }

    @Test
    void disabledJobsAreNeverCandidates() {
        List<WorkJob> ranked = WorkJobScheduler.rank(DEFAULT_ORDER, job -> false, job -> 3, job -> Long.MIN_VALUE);

        assertTrue(ranked.isEmpty());
        assertTrue(WorkJobScheduler.selectEligibleJob(ranked, job -> true).isEmpty());
    }

    @Test
    void returnsEmptyWhenNoCandidateHasWork() {
        List<WorkJob> ranked = rankAllEnabled(DEFAULT_ORDER, Map.of(), Map.of());

        assertTrue(WorkJobScheduler.selectEligibleJob(ranked, job -> false).isEmpty());
    }

    @Test
    void skipsHigherRankedJobsThatHaveNoWork() {
        List<WorkJob> ranked = rankAllEnabled(DEFAULT_ORDER, Map.of(), Map.of());
        Set<WorkJob> hasWork = Set.of(WorkJob.FARMING);

        assertEquals(Optional.of(WorkJob.FARMING), WorkJobScheduler.selectEligibleJob(ranked, hasWork::contains));
    }

    @Test
    void lowerTierNumberOutranksThePlayersOrder() {
        List<WorkJob> ranked = rankAllEnabled(DEFAULT_ORDER, Map.of(WorkJob.WOOD_CUTTING, 1), Map.of());

        assertEquals(WorkJob.WOOD_CUTTING, ranked.get(0), "a tier 1 job must rank ahead of tier 3 jobs listed before it");
        assertEquals(WorkJob.MINING, ranked.get(1), "the remaining tier 3 jobs keep the player's order");
    }

    @Test
    void withinATierTheLeastRecentlyServedJobRanksFirst() {
        Map<WorkJob, Long> lastServed = Map.of(WorkJob.MINING, 500L, WorkJob.FISHING, 100L);
        List<WorkJob> ranked = rankAllEnabled(List.of(WorkJob.MINING, WorkJob.FISHING, WorkJob.FARMING), Map.of(), lastServed);

        assertEquals(List.of(WorkJob.FARMING, WorkJob.FISHING, WorkJob.MINING), ranked,
                "never-served first, then oldest service, then the most recently served job");
    }

    @Test
    void serviceHistoryNeverPromotesAJobAcrossATierBoundary() {
        Map<WorkJob, Long> lastServed = Map.of(WorkJob.MINING, 900L);
        List<WorkJob> ranked = rankAllEnabled(List.of(WorkJob.MINING, WorkJob.FISHING), Map.of(WorkJob.MINING, 2), lastServed);

        assertEquals(WorkJob.MINING, ranked.get(0), "a recently served tier 2 job still outranks a never-served tier 3 job");
    }

    @Test
    void reorderingChangesTheWinnerAmongOtherwiseEqualJobs() {
        List<WorkJob> ranked = rankAllEnabled(List.of(WorkJob.CRAFTING, WorkJob.COOKING, WorkJob.MINING), Map.of(), Map.of());

        assertEquals(Optional.of(WorkJob.CRAFTING), WorkJobScheduler.selectEligibleJob(ranked, job -> true));
    }

    @Test
    void returnsEmptyForEmptyOrder() {
        List<WorkJob> ranked = rankAllEnabled(List.of(), Map.of(), Map.of());

        assertTrue(WorkJobScheduler.selectEligibleJob(ranked, job -> true).isEmpty());
    }
}
