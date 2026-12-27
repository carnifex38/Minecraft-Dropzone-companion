package com.dorosz.dropzone.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatchUpSprintTest {
    private static double sqr(double blocks) {
        return blocks * blocks;
    }

    @Test
    void aCompanionWalkingCloseBehindDoesNotSprint() {
        assertFalse(CatchUpSprint.keepsSprinting(false, sqr(5.0D), sqr(4.0D)));
        assertFalse(CatchUpSprint.keepsSprinting(false, sqr(7.9D), sqr(6.9D)));
    }

    @Test
    void aCompanionEightBlocksBehindStartsSprinting() {
        assertTrue(CatchUpSprint.keepsSprinting(false, sqr(8.0D), sqr(7.0D)));
        assertTrue(CatchUpSprint.keepsSprinting(false, sqr(11.0D), sqr(10.0D)));
    }

    @Test
    void aCompanionCatchingUpKeepsSprintingInsideTheStartDistance() {
        assertTrue(CatchUpSprint.keepsSprinting(true, sqr(6.0D), sqr(5.0D)));
        assertTrue(CatchUpSprint.keepsSprinting(true, sqr(4.0D), sqr(3.1D)));
    }

    @Test
    void aCompanionCatchingUpStopsSprintingThreeBlocksFromItsPlace() {
        assertFalse(CatchUpSprint.keepsSprinting(true, sqr(4.0D), sqr(3.0D)));
        assertFalse(CatchUpSprint.keepsSprinting(true, sqr(2.0D), sqr(1.0D)));
    }

    @Test
    void aCompanionAlreadyAtAPlaceFarFromTheOwnerDoesNotStartSprinting() {
        assertFalse(CatchUpSprint.keepsSprinting(false, sqr(9.0D), sqr(1.0D)));
    }
}
