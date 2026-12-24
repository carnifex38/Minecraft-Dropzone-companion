package com.dorosz.dropzone.client.healthbar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HealthBarLayoutTest {
    private static final float TOLERANCE = 0.0005F;

    @Test
    void theLowestEdgeClearsTheTopOfTheHatLayerByTheClearance() {
        assertEquals(
                HealthBarLayout.HAT_TOP_ABOVE_FIGURE_HEIGHT + HealthBarLayout.CLEARANCE_ABOVE_HAT,
                HealthBarLayout.lowestEdgeAboveFigureHeight(),
                TOLERANCE
        );
        assertTrue(HealthBarLayout.CLEARANCE_ABOVE_HAT >= 0.08F);
    }

    @Test
    void theOuterBottomEdgeOfTheFirstStripSitsAtTheClearanceAboveTheHat() {
        float lowestWorldHeight = HealthBarLayout.originAboveFigureHeight() - (HealthBarLayout.STRIP_BOTTOM + HealthBarLayout.BORDER) * HealthBarLayout.UNIT;
        assertEquals(HealthBarLayout.lowestEdgeAboveFigureHeight(), lowestWorldHeight, TOLERANCE);
        assertTrue(HealthBarLayout.BAR_BOTTOM < HealthBarLayout.STRIP_TOP);
    }

    @Test
    void theStripSitsDirectlyUnderTheBarWithTheBordersTouching() {
        float barOuterBottom = HealthBarLayout.BAR_BOTTOM + HealthBarLayout.BORDER;
        float stripOuterTop = HealthBarLayout.STRIP_TOP - HealthBarLayout.BORDER;
        assertEquals(stripOuterTop, barOuterBottom, TOLERANCE);
    }

    @Test
    void aStaminaStripTakesTheManaStripsPlaceWhenThereIsNoManaStrip() {
        assertEquals(HealthBarLayout.STRIP_TOP, HealthBarLayout.staminaStripTop(false), TOLERANCE);
        assertEquals(HealthBarLayout.STRIP_BOTTOM, HealthBarLayout.staminaStripBottom(false), TOLERANCE);
    }

    @Test
    void aStaminaStripUnderAManaStripSharesOneBorderWithItAndIsAsTall() {
        assertEquals(HealthBarLayout.STRIP_BOTTOM + HealthBarLayout.BORDER, HealthBarLayout.staminaStripTop(true), TOLERANCE);
        assertEquals(
                HealthBarLayout.STRIP_HEIGHT,
                HealthBarLayout.staminaStripBottom(true) - HealthBarLayout.staminaStripTop(true),
                TOLERANCE
        );
    }

    @Test
    void aStaminaStripUnderAManaStripStillClearsTheTopOfTheHatLayer() {
        float lowestWorldHeight = HealthBarLayout.originAboveFigureHeight()
                - (HealthBarLayout.staminaStripBottom(true) + HealthBarLayout.BORDER) * HealthBarLayout.UNIT;
        assertTrue(lowestWorldHeight - HealthBarLayout.HAT_TOP_ABOVE_FIGURE_HEIGHT >= 0.02F);
    }

    @Test
    void theTopEdgeIsTheBarsOuterTopEdge() {
        float outerHeight = (HealthBarLayout.STRIP_BOTTOM + HealthBarLayout.BORDER) - (HealthBarLayout.BAR_TOP - HealthBarLayout.BORDER);
        assertEquals(
                HealthBarLayout.lowestEdgeAboveFigureHeight() + outerHeight * HealthBarLayout.UNIT,
                HealthBarLayout.topEdgeAboveFigureHeight(),
                TOLERANCE
        );
    }

    @Test
    void theNameTagIsLiftedExactlyEnoughToSitJustAboveTheBar() {
        float lift = HealthBarLayout.nameTagLift();
        assertTrue(lift > 0.0F);
        assertEquals(
                HealthBarLayout.topEdgeAboveFigureHeight() + HealthBarLayout.NAME_TAG_GAP_ABOVE_BAR,
                HealthBarLayout.NAME_TAG_BACKGROUND_BOTTOM_ABOVE_FIGURE_HEIGHT + lift,
                TOLERANCE
        );
    }

    @Test
    void theBarIsOneBlockWideAndCentred() {
        assertEquals(1.0F, HealthBarLayout.BAR_WIDTH * HealthBarLayout.UNIT, TOLERANCE);
        assertEquals(-HealthBarLayout.RIGHT, HealthBarLayout.LEFT, TOLERANCE);
    }
}
