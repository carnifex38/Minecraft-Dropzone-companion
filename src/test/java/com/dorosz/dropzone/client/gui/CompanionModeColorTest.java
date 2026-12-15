package com.dorosz.dropzone.client.gui;

import com.dorosz.dropzone.entity.CompanionMode;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanionModeColorTest {
    private static int red(int argb) {
        return argb >> 16 & 0xFF;
    }

    private static int green(int argb) {
        return argb >> 8 & 0xFF;
    }

    private static int blue(int argb) {
        return argb & 0xFF;
    }

    @Test
    void aCompanionAtHomeIsYellow() {
        int color = CompanionModeColor.of(CompanionMode.HOME);
        assertEquals(0xFF, color >>> 24, "the colour must be opaque");
        assertTrue(red(color) >= 0xD0 && green(color) >= 0xC0, "not bright enough in red and green to read as yellow");
        assertTrue(blue(color) <= 0x80, "too much blue to read as yellow");
        assertTrue(Math.abs(red(color) - green(color)) <= 0x30, "red and green are too far apart to read as yellow");
    }

    @Test
    void aCompanionFollowingIsGreen() {
        int color = CompanionModeColor.of(CompanionMode.FOLLOW);
        assertEquals(0xFF, color >>> 24, "the colour must be opaque");
        assertTrue(green(color) >= 0xC0, "not bright enough to read as green");
        assertTrue(green(color) - red(color) >= 0x50 && green(color) - blue(color) >= 0x50, "red or blue is too strong to read as green");
    }

    @Test
    void stayingAndWanderingStayGreyAndEveryStateLooksDifferent() {
        int staying = CompanionModeColor.of(CompanionMode.STAY);
        assertEquals(staying, CompanionModeColor.of(CompanionMode.WANDER));
        assertEquals(red(staying), green(staying));
        assertEquals(green(staying), blue(staying));
        assertNotEquals(staying, CompanionModeColor.of(CompanionMode.HOME));
        assertNotEquals(staying, CompanionModeColor.of(CompanionMode.FOLLOW));
        assertNotEquals(CompanionModeColor.of(CompanionMode.HOME), CompanionModeColor.of(CompanionMode.FOLLOW));
    }
}
