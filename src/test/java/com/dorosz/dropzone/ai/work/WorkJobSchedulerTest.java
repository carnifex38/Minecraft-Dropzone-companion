package com.dorosz.dropzone.ai.work;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.entity.WorkJob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkJobSchedulerTest {
    private static final List<WorkJob> DEFAULT_ORDER = List.of(WorkJob.values());

    @Test
    void picksFirstEnabledAndReadyJobInOrder() {
        Optional<WorkJob> result = WorkJobScheduler.selectEligibleJob(
                DEFAULT_ORDER,
                job -> true,
                job -> true
        );

        assertEquals(Optional.of(WorkJob.MINING), result);
    }

    @Test
    void returnsEmptyWhenAllJobsDisabled() {
        Optional<WorkJob> result = WorkJobScheduler.selectEligibleJob(
                DEFAULT_ORDER,
                job -> false,
                job -> true
        );

        assertTrue(result.isEmpty());
    }

    @Test
    void returnsEmptyWhenNoJobIsDomainReady() {
        Optional<WorkJob> result = WorkJobScheduler.selectEligibleJob(
                DEFAULT_ORDER,
                job -> true,
                job -> false
        );

        assertTrue(result.isEmpty());
    }

    @Test
    void skipsHigherPriorityJobThatIsNotDomainReady() {
        Set<WorkJob> ready = Set.of(WorkJob.FARMING);

        Optional<WorkJob> result = WorkJobScheduler.selectEligibleJob(
                DEFAULT_ORDER,
                job -> true,
                ready::contains
        );

        assertEquals(Optional.of(WorkJob.FARMING), result);
    }

    @Test
    void skipsEnabledButNotReadyJobInFavorOfNextEligible() {
        Set<WorkJob> enabled = Set.of(WorkJob.MINING, WorkJob.WOOD_CUTTING);
        Set<WorkJob> ready = Set.of(WorkJob.WOOD_CUTTING);

        Optional<WorkJob> result = WorkJobScheduler.selectEligibleJob(
                DEFAULT_ORDER,
                enabled::contains,
                ready::contains
        );

        assertEquals(Optional.of(WorkJob.WOOD_CUTTING), result);
    }

    @Test
    void reorderingChangesTheWinnerAmongEquallyEligibleJobs() {
        List<WorkJob> reordered = List.of(WorkJob.CRAFTING, WorkJob.COOKING, WorkJob.MINING);

        Optional<WorkJob> result = WorkJobScheduler.selectEligibleJob(
                reordered,
                job -> true,
                job -> true
        );

        assertEquals(Optional.of(WorkJob.CRAFTING), result);
    }

    @Test
    void returnsEmptyForEmptyOrder() {
        Optional<WorkJob> result = WorkJobScheduler.selectEligibleJob(
                List.of(),
                job -> true,
                job -> true
        );

        assertTrue(result.isEmpty());
    }
}
