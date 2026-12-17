package com.dorosz.dropzone.client.wheel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class WheelOffsetTest {
    @Test
    void movingAddsToTheOffset() {
        WheelOffset moved = WheelOffset.ZERO.plus(3.0D, -4.0D);
        assertEquals(3.0D, moved.dx());
        assertEquals(-4.0D, moved.dy());
        assertEquals(5.0D, moved.length(), 1.0E-9D);
    }

    @Test
    void anOffsetInsideTheLimitIsLeftAlone() {
        WheelOffset inside = new WheelOffset(3.0D, 4.0D);
        assertSame(inside, inside.clampedTo(10.0D));
    }

    @Test
    void anOffsetBeyondTheLimitIsPulledBackAlongTheSameDirection() {
        WheelOffset clamped = new WheelOffset(30.0D, 40.0D).clampedTo(10.0D);
        assertEquals(6.0D, clamped.dx(), 1.0E-9D);
        assertEquals(8.0D, clamped.dy(), 1.0E-9D);
        assertEquals(10.0D, clamped.length(), 1.0E-9D);
    }

    @Test
    void theZeroOffsetSurvivesAZeroLimit() {
        assertSame(WheelOffset.ZERO, WheelOffset.ZERO.clampedTo(0.0D));
    }
}
