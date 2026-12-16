package com.dorosz.dropzone.client.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CellGridLayoutTest {
    private static final CellGridLayout LAYOUT = new CellGridLayout(64, 34, 0, 0);

    @Test
    void aGridNarrowerThanOneCellStillHasOneColumn() {
        assertEquals(1, LAYOUT.columns(10));
        assertEquals(1, LAYOUT.columns(0));
    }

    @Test
    void columnsAreHowManyWholeCellsFit() {
        assertEquals(2, LAYOUT.columns(191), "one pixel short of three cells");
        assertEquals(3, LAYOUT.columns(192));
        assertEquals(3, LAYOUT.columns(200));
        assertEquals(4, LAYOUT.columns(256));
    }

    @Test
    void contentThatFitsTheGridDoesNotScroll() {
        assertEquals(0, LAYOUT.maxScroll(3, 200, 100));
        assertEquals(0, LAYOUT.maxScroll(0, 200, 100));
    }

    @Test
    void aPartiallyFilledLastRowStillCountsAsARow() {
        assertEquals(3 * 34 - 50, LAYOUT.maxScroll(7, 200, 50), "seven entries over three columns are three rows");
        assertEquals(2 * 34 - 50, LAYOUT.maxScroll(6, 200, 50), "six entries over three columns are two rows");
    }

    @Test
    void scrollIsClampedBetweenTheTopAndTheEndOfTheContent() {
        int maxScroll = LAYOUT.maxScroll(7, 200, 50);
        assertEquals(0, LAYOUT.clampScroll(-20, 7, 200, 50));
        assertEquals(maxScroll, LAYOUT.clampScroll(1000, 7, 200, 50));
        assertEquals(10, LAYOUT.clampScroll(10, 7, 200, 50));
    }

    @Test
    void aWheelNotchMovesHalfACellAgainstTheWheelDirection() {
        assertEquals(17, LAYOUT.scrolledByWheel(0, -1, 7, 200, 50), "wheel down scrolls the content up");
        assertEquals(0, LAYOUT.scrolledByWheel(17, 1, 7, 200, 50), "wheel up scrolls back");
    }

    @Test
    void theWheelNeverScrollsPastEitherEnd() {
        assertEquals(0, LAYOUT.scrolledByWheel(0, 5, 7, 200, 50));
        assertEquals(LAYOUT.maxScroll(7, 200, 50), LAYOUT.scrolledByWheel(0, -50, 7, 200, 50));
    }

    @Test
    void cellsFillRowsLeftToRight() {
        assertEquals(0, LAYOUT.cellLeft(0, 200));
        assertEquals(64, LAYOUT.cellLeft(1, 200));
        assertEquals(128, LAYOUT.cellLeft(2, 200));
        assertEquals(0, LAYOUT.cellLeft(3, 200));
        assertEquals(0, LAYOUT.cellTop(2, 200, 0));
        assertEquals(34, LAYOUT.cellTop(3, 200, 0));
        assertEquals(68, LAYOUT.cellTop(6, 200, 0));
    }

    @Test
    void scrollingShiftsCellsUpByWholePixels() {
        assertEquals(34 - 10, LAYOUT.cellTop(3, 200, 10.9));
        assertEquals(-10, LAYOUT.cellTop(0, 200, 10.9));
    }

    @Test
    void aCellIsOutsideTheViewportOnlyOnceItIsEntirelyPastAnEdge() {
        assertFalse(LAYOUT.isOutsideViewport(-34, 100), "a cell whose bottom edge touches the top is still inside");
        assertTrue(LAYOUT.isOutsideViewport(-35, 100));
        assertFalse(LAYOUT.isOutsideViewport(100, 100), "a cell whose top edge touches the bottom is still inside");
        assertTrue(LAYOUT.isOutsideViewport(101, 100));
    }
}
