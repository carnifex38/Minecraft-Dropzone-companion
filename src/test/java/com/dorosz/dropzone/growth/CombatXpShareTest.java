package com.dorosz.dropzone.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.state.CombatXpShare;

class CombatXpShareTest {
    @Test
    void halfOfAnOrbIsTheShare() {
        assertEquals(5, CombatXpShare.shareOf(10, 0.5D));
        assertEquals(37, CombatXpShare.shareOf(74, 0.5D));
    }

    @Test
    void theShareRoundsDown() {
        assertEquals(3, CombatXpShare.shareOf(7, 0.5D));
        assertEquals(0, CombatXpShare.shareOf(1, 0.5D));
        assertEquals(2, CombatXpShare.shareOf(5, 0.5D));
    }

    @Test
    void aFullShareGivesTheWholeOrbAndMoreThanFullIsClamped() {
        assertEquals(10, CombatXpShare.shareOf(10, 1.0D));
        assertEquals(10, CombatXpShare.shareOf(10, 2.0D));
        assertEquals(Integer.MAX_VALUE, CombatXpShare.shareOf(Integer.MAX_VALUE, 1.0D));
    }

    @Test
    void anOrbWithNothingInItOrAShareOfNothingGivesNothing() {
        assertEquals(0, CombatXpShare.shareOf(0, 0.5D));
        assertEquals(0, CombatXpShare.shareOf(-4, 0.5D));
        assertEquals(0, CombatXpShare.shareOf(10, 0.0D));
        assertEquals(0, CombatXpShare.shareOf(10, -0.5D));
        assertEquals(0, CombatXpShare.shareOf(10, Double.NaN));
    }

    @Test
    void theRadiusIsInclusiveAndMeasuredInSquaredDistance() {
        assertTrue(CombatXpShare.isWithin(31.0D * 31.0D, 32));
        assertTrue(CombatXpShare.isWithin(32.0D * 32.0D, 32));
        assertFalse(CombatXpShare.isWithin(32.0D * 32.0D + 0.01D, 32));
    }

    @Test
    void aZeroRadiusOnlyReachesTheSamePoint() {
        assertTrue(CombatXpShare.isWithin(0.0D, 0));
        assertFalse(CombatXpShare.isWithin(1.0D, 0));
    }

    @Test
    void aNegativeRadiusReachesNobody() {
        assertFalse(CombatXpShare.isWithin(0.0D, -1));
    }
}
