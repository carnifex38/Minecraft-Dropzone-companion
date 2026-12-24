package com.dorosz.dropzone.growth.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class GrowthBoardsTest {
    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_OWNER = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Test
    void aMarkHelpsEveryCompanionOfTheSameOwnerUntilItExpires() {
        MarkBoard marks = new MarkBoard();
        marks.mark(42, OWNER, 0.1D, 0L, 100);
        assertEquals(0.1D, marks.bonusFor(42, OWNER, 50L), 1.0e-9D);
        assertEquals(0.0D, marks.bonusFor(42, OTHER_OWNER, 50L), 1.0e-9D);
        assertEquals(0.0D, marks.bonusFor(43, OWNER, 50L), 1.0e-9D);
        assertEquals(0.0D, marks.bonusFor(42, OWNER, 100L), 1.0e-9D);
        assertEquals(0, marks.size());
    }

    @Test
    void reMarkingRefreshesTheTimerAndKeepsTheStrongerBonus() {
        MarkBoard marks = new MarkBoard();
        marks.mark(42, OWNER, 0.1D, 0L, 100);
        marks.mark(42, OWNER, 0.05D, 90L, 100);
        assertEquals(0.1D, marks.bonusFor(42, OWNER, 150L), 1.0e-9D);
        marks.mark(42, OWNER, 0.2D, 120L, 100);
        assertEquals(0.2D, marks.bonusFor(42, OWNER, 130L), 1.0e-9D);
    }

    @Test
    void aDeadTargetsMarkCanBeCleared() {
        MarkBoard marks = new MarkBoard();
        marks.mark(42, OWNER, 0.1D, 0L, 100);
        marks.clearTarget(42);
        assertEquals(0.0D, marks.bonusFor(42, OWNER, 1L), 1.0e-9D);
    }

    @Test
    void theBoardPrunesExpiredMarksWhenItGrows() {
        MarkBoard marks = new MarkBoard();
        for (int target = 0; target < 64; target++) {
            marks.mark(target, OWNER, 0.1D, 0L, 10);
        }
        marks.mark(1000, OWNER, 0.1D, 500L, 10);
        assertEquals(1, marks.size());
    }

    @Test
    void anAuraReachesOnlyTheCarrierAndItsNeighboursInsideTheRadius() {
        AuraBoard auras = new AuraBoard();
        auras.register(OWNER, 1, new ActiveGrowth.AuraSpec(0.1D, 8.0D));
        Map<Integer, Double> distances = Map.of(1, 0.0D);
        assertEquals(0.1D, auras.reductionFor(OWNER, id -> distances.getOrDefault(id, Double.POSITIVE_INFINITY)), 1.0e-9D);
        assertEquals(0.1D, auras.reductionFor(OWNER, id -> 64.0D), 1.0e-9D);
        assertEquals(0.0D, auras.reductionFor(OWNER, id -> 64.1D), 1.0e-9D);
        assertEquals(0.0D, auras.reductionFor(OTHER_OWNER, id -> 0.0D), 1.0e-9D);
        assertEquals(0.0D, auras.reductionFor(OWNER, id -> Double.POSITIVE_INFINITY), 1.0e-9D);
    }

    @Test
    void twoCarriersCountAsTheStrongestOneAndUnregisteringStopsTheAura() {
        AuraBoard auras = new AuraBoard();
        auras.register(OWNER, 1, new ActiveGrowth.AuraSpec(0.1D, 8.0D));
        auras.register(OWNER, 2, new ActiveGrowth.AuraSpec(0.125D, 8.0D));
        assertEquals(0.125D, auras.reductionFor(OWNER, id -> 1.0D), 1.0e-9D);
        assertEquals(2, auras.carrierCount());
        auras.unregister(OWNER, 2);
        assertEquals(0.1D, auras.reductionFor(OWNER, id -> 1.0D), 1.0e-9D);
        auras.unregister(OWNER, 1);
        assertFalse(auras.hasCarriers(OWNER));
        assertTrue(auras.carrierCount() == 0);
    }
}
