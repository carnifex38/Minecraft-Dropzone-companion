package com.dorosz.dropzone.ai.work;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TickThrottleTest {
    @Test
    void firstCheckIsAlwaysReady() {
        TickThrottle throttle = new TickThrottle();

        assertTrue(throttle.ready(1_000_000L, 40L), "a throttle that has never fired should be ready on its first check");
    }

    @Test
    void doesNotAccumulateReadyChecksIntoALongerCooldown() {
        TickThrottle throttle = new TickThrottle();

        assertTrue(throttle.ready(40L, 40L));
        assertFalse(throttle.ready(79L, 40L), "throttle imposed a longer wait after a successful check");
        assertTrue(throttle.ready(80L, 40L), "throttle's interval grew after repeated ready checks");
    }

    @Test
    void readyTicksSnapToTheIntervalPhaseEvenWhenTheFirstCheckLandsOffPhase() {
        TickThrottle throttle = new TickThrottle();

        assertTrue(throttle.ready(1_000_013L, 40L));
        assertFalse(throttle.ready(1_000_039L, 40L), "throttle fired before the next phase-aligned tick");
        assertTrue(throttle.ready(1_000_040L, 40L), "throttle did not realign to a multiple of its interval after an off-phase first check");
    }

    @Test
    void differentPhaseOffsetsLandOnDifferentTicks() {
        TickThrottle first = new TickThrottle(0L);
        TickThrottle second = new TickThrottle(20L);

        assertTrue(first.ready(1_000_000L, 40L));
        assertTrue(second.ready(1_000_000L, 40L));

        assertFalse(first.ready(1_000_020L, 40L), "zero-offset throttle fired on the offset phase instead of its own");
        assertTrue(second.ready(1_000_020L, 40L), "offset throttle did not fire on its own phase");
        assertTrue(first.ready(1_000_040L, 40L), "zero-offset throttle should fire on a multiple of its interval");
        assertFalse(second.ready(1_000_040L, 40L), "offset throttle fired on the zero-offset phase instead of its own");
        assertTrue(second.ready(1_000_060L, 40L), "offset throttle did not fire on its next phase tick");
    }

    @Test
    void ticksUntilReadyIsZeroBeforeTheFirstCheck() {
        TickThrottle throttle = new TickThrottle();

        assertEquals(0L, throttle.ticksUntilReady(1_000_000L, 40L), "a throttle that has never fired should report zero ticks remaining");
    }

    @Test
    void ticksUntilReadyCountsDownAfterAReadyCheckAndReachesZeroExactlyWhenReadyWould() {
        TickThrottle throttle = new TickThrottle();

        assertTrue(throttle.ready(0L, 40L));
        assertEquals(40L, throttle.ticksUntilReady(0L, 40L), "immediately after firing, the full interval should remain");
        assertEquals(20L, throttle.ticksUntilReady(20L, 40L), "halfway through the interval, half should remain");
        assertEquals(0L, throttle.ticksUntilReady(40L, 40L), "ticksUntilReady should reach zero exactly when ready() would next return true");
        assertTrue(throttle.ready(40L, 40L), "ready() should agree with ticksUntilReady reaching zero");
    }

    @Test
    void ticksUntilReadyNeverGoesNegative() {
        TickThrottle throttle = new TickThrottle();

        assertTrue(throttle.ready(100L, 40L));
        assertEquals(0L, throttle.ticksUntilReady(1_000L, 40L), "long after the interval has elapsed, remaining ticks should clamp at zero, not go negative");
    }
}
