package com.dorosz.dropzone.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StaminaStripTest {
    private static final float MOST = 15.0F;
    private static final float TOLERANCE = 0.0001F;

    @Test
    void aFullPoolReadsOneHundredAndAnEmptyOneZero() {
        assertEquals(StaminaStrip.FULL_PERCENT, StaminaStrip.percentOf(MOST, MOST));
        assertEquals(StaminaStrip.FULL_PERCENT, StaminaStrip.percentOf(MOST + 1.0F, MOST));
        assertEquals(0, StaminaStrip.percentOf(0.0F, MOST));
        assertEquals(0, StaminaStrip.percentOf(-1.0F, MOST));
    }

    @Test
    void aPoolThatIsNotFullNeverReadsFullHoweverLittleIsMissing() {
        assertEquals(StaminaStrip.HIGHEST_PERCENT_BELOW_FULL, StaminaStrip.percentOf(MOST - 0.001F, MOST));
        assertEquals(StaminaStrip.HIGHEST_PERCENT_BELOW_FULL, StaminaStrip.percentOf(MOST * 0.996F, MOST));
        assertEquals(80, StaminaStrip.percentOf(12.0F, MOST));
        assertEquals(73, StaminaStrip.percentOf(11.0F, MOST));
    }

    @Test
    void aCompanionWithNoPoolHasNoReading() {
        assertEquals(StaminaStrip.NO_STAMINA_PERCENT, StaminaStrip.percentOf(0.0F, 0.0F));
        assertEquals(StaminaStrip.NO_STAMINA_PERCENT, StaminaStrip.percentOf(5.0F, -1.0F));
        assertFalse(StaminaStrip.isAStaminaReading(StaminaStrip.NO_STAMINA_PERCENT));
        assertTrue(StaminaStrip.isAStaminaReading(0));
        assertTrue(StaminaStrip.isAStaminaReading(StaminaStrip.FULL_PERCENT));
    }

    @Test
    void thereIsSomethingToShowOnlyWhileStaminaIsBelowFull() {
        assertTrue(StaminaStrip.hasSomethingToShow(0));
        assertTrue(StaminaStrip.hasSomethingToShow(50));
        assertTrue(StaminaStrip.hasSomethingToShow(StaminaStrip.HIGHEST_PERCENT_BELOW_FULL));
        assertFalse(StaminaStrip.hasSomethingToShow(StaminaStrip.FULL_PERCENT));
        assertFalse(StaminaStrip.hasSomethingToShow(StaminaStrip.NO_STAMINA_PERCENT));
    }

    @Test
    void theFilledShareOfTheStripFollowsThePercent() {
        assertEquals(0.0F, StaminaStrip.fractionOf(0), TOLERANCE);
        assertEquals(0.5F, StaminaStrip.fractionOf(50), TOLERANCE);
        assertEquals(1.0F, StaminaStrip.fractionOf(StaminaStrip.FULL_PERCENT), TOLERANCE);
        assertEquals(0.0F, StaminaStrip.fractionOf(StaminaStrip.NO_STAMINA_PERCENT), TOLERANCE);
        assertEquals(1.0F, StaminaStrip.fractionOf(250), TOLERANCE);
    }
}
