package com.dorosz.dropzone.ai.pathfinding;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathSearchBudgetTest {
    @BeforeEach
    @AfterEach
    void reset() {
        PathSearchBudget.reset();
    }

    @Test
    void navigationVisitLimitScalesWithTargetDistanceBetweenItsBounds() {
        assertEquals(PathSearchBudget.MIN_NAVIGATION_NODES, PathSearchBudget.navigationVisitLimit(0.0D));
        assertEquals(PathSearchBudget.MIN_NAVIGATION_NODES, PathSearchBudget.navigationVisitLimit(5.0D));
        assertEquals(20 * PathSearchBudget.NAVIGATION_NODES_PER_BLOCK, PathSearchBudget.navigationVisitLimit(20.0D));
        assertEquals(40 * PathSearchBudget.NAVIGATION_NODES_PER_BLOCK, PathSearchBudget.navigationVisitLimit(40.0D));
        assertEquals(PathSearchBudget.MAX_NAVIGATION_NODES, PathSearchBudget.navigationVisitLimit(64.0D));
        assertEquals(PathSearchBudget.MAX_NAVIGATION_NODES, PathSearchBudget.navigationVisitLimit(500.0D));
    }

    @Test
    void aMinimumLiftsShortSearchesWithoutCappingLongOnes() {
        assertEquals(PathSearchBudget.BED_WALK_NODES, PathSearchBudget.navigationVisitLimit(0.0D, PathSearchBudget.BED_WALK_NODES));
        assertEquals(PathSearchBudget.BED_WALK_NODES, PathSearchBudget.navigationVisitLimit(3.0D, PathSearchBudget.BED_WALK_NODES));
        assertEquals(PathSearchBudget.BED_WALK_NODES, PathSearchBudget.navigationVisitLimit(20.0D, PathSearchBudget.BED_WALK_NODES));
        assertEquals(40 * PathSearchBudget.NAVIGATION_NODES_PER_BLOCK, PathSearchBudget.navigationVisitLimit(40.0D, PathSearchBudget.BED_WALK_NODES));
        assertEquals(PathSearchBudget.MAX_NAVIGATION_NODES, PathSearchBudget.navigationVisitLimit(500.0D, PathSearchBudget.BED_WALK_NODES));
        assertEquals(PathSearchBudget.navigationVisitLimit(20.0D), PathSearchBudget.navigationVisitLimit(20.0D, 0));
    }

    @Test
    void theBedWalkBudgetIsAboutHalfTheLargestSearchBecauseABedNoPathReachesSweepsAllOfIt() {
        assertEquals(1536, PathSearchBudget.BED_WALK_NODES);
        assertTrue(PathSearchBudget.BED_WALK_NODES > PathSearchBudget.MIN_NAVIGATION_NODES);
        assertTrue(PathSearchBudget.BED_WALK_NODES <= PathSearchBudget.MAX_NAVIGATION_NODES / 2);
    }

    @Test
    void tickBudgetIsExhaustedOnceTheTimeCapIsReachedAndStartsFreshOnTheNextTick() {
        assertFalse(PathSearchBudget.isExhausted(5L));
        PathSearchBudget.charge(5L, PathSearchBudget.MAX_NANOS_PER_TICK - 1L, false);
        assertFalse(PathSearchBudget.isExhausted(5L), "one nanosecond under the cap must still allow full searches");
        PathSearchBudget.charge(5L, 1L, false);
        assertTrue(PathSearchBudget.isExhausted(5L), "reaching the cap must exhaust the tick");
        assertEquals(2, PathSearchBudget.searchesThisTick(5L));
        assertEquals(PathSearchBudget.MAX_NANOS_PER_TICK, PathSearchBudget.spentNanosThisTick(5L));

        assertFalse(PathSearchBudget.isExhausted(6L), "a new tick starts with a fresh budget");
        assertEquals(0, PathSearchBudget.searchesThisTick(6L));
        assertEquals(0L, PathSearchBudget.spentNanosThisTick(6L));
    }

    @Test
    void degradedSearchesAreCountedSeparatelyFromTheTotal() {
        PathSearchBudget.charge(7L, 100L, false);
        PathSearchBudget.charge(7L, 100L, true);
        assertEquals(2, PathSearchBudget.searchesThisTick(7L));
        assertEquals(1, PathSearchBudget.degradedSearchesThisTick(7L));
        assertEquals(0, PathSearchBudget.degradedSearchesThisTick(8L));
    }
}
