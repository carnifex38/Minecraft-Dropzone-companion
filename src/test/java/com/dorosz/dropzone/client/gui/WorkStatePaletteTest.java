package com.dorosz.dropzone.client.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WorkStatePaletteTest {
    private static int red(int argb) {
        return (argb >> 16) & 0xFF;
    }

    private static int green(int argb) {
        return (argb >> 8) & 0xFF;
    }

    private static int alpha(int argb) {
        return (argb >>> 24) & 0xFF;
    }

    @Test
    void aWorkingSiteIsGreen() {
        int border = WorkStatePalette.border(true);

        assertTrue(green(border) > red(border), "working should read green");
        assertEquals(WorkStatePalette.WORKING, border);
    }

    @Test
    void aPausedSiteIsRed() {
        int border = WorkStatePalette.border(false);

        assertTrue(red(border) > green(border), "paused should read red");
        assertEquals(WorkStatePalette.PAUSED, border);
    }

    @Test
    void theFillUsesTheSameHueAsTheBorderButIsTranslucent() {
        for (boolean working : new boolean[] {true, false}) {
            int border = WorkStatePalette.border(working);
            int fill = WorkStatePalette.fill(working, false);

            assertEquals(border & 0xFFFFFF, fill & 0xFFFFFF);
            assertTrue(alpha(fill) < alpha(border));
            assertTrue(alpha(fill) > 0);
        }
    }

    @Test
    void hoveringBrightensTheFillWithoutChangingItsColor() {
        for (boolean working : new boolean[] {true, false}) {
            int idle = WorkStatePalette.fill(working, false);
            int hovered = WorkStatePalette.fill(working, true);

            assertEquals(idle & 0xFFFFFF, hovered & 0xFFFFFF);
            assertTrue(alpha(hovered) > alpha(idle));
        }
    }

    @Test
    void theTwoStatesLookDifferent() {
        assertNotEquals(WorkStatePalette.fill(true, false), WorkStatePalette.fill(false, false));
        assertNotEquals(WorkStatePalette.border(true), WorkStatePalette.border(false));
    }
}
