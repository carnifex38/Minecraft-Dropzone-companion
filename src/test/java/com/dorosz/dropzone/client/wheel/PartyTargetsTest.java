package com.dorosz.dropzone.client.wheel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyTargetsTest {
    @Test
    void allAndEachFollowingCompanionAreSelectableAndNothingBeyondThem() {
        assertTrue(PartyTargets.isSelectable(0, 2));
        assertTrue(PartyTargets.isSelectable(2, 2));
        assertFalse(PartyTargets.isSelectable(3, 2));
        assertFalse(PartyTargets.isSelectable(-1, 2));
    }

    @Test
    void aTargetThatNoLongerExistsFallsBackToAll() {
        assertEquals(PartyTargets.ALL, PartyTargets.clamp(3, 2));
        assertEquals(2, PartyTargets.clamp(2, 2));
    }

    @Test
    void steppingWrapsAroundInBothDirections() {
        assertEquals(1, PartyTargets.step(0, 1, 3));
        assertEquals(0, PartyTargets.step(3, 1, 3));
        assertEquals(3, PartyTargets.step(0, -1, 3));
    }

    @Test
    void withNoCompanionsTheOnlyTargetIsAll() {
        assertEquals(0, PartyTargets.step(0, 1, 0));
        assertEquals(0, PartyTargets.step(0, -1, 0));
    }

    @Test
    void steppingFromATargetThatDroppedOutStartsFromAll() {
        assertEquals(1, PartyTargets.step(3, 1, 2));
    }

    @Test
    void theOrdersAreAFixedFourInClockwiseOrder() {
        assertEquals(4, PartyOrder.values().length);
        assertSame(PartyOrder.ATTACK, PartyOrder.atSliceIndex(0));
        assertSame(PartyOrder.STANCE, PartyOrder.atSliceIndex(3));
        assertSame(PartyOrder.ATTACK, PartyOrder.atSliceIndex(4));
        assertSame(PartyOrder.STANCE, PartyOrder.atSliceIndex(-1));
    }
}
