package com.dorosz.dropzone.ai.work;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TickThrottleTest {
    @Test
    void notReadyBeforeTheFirstIntervalElapses() {
        TickThrottle throttle = new TickThrottle();

        assertFalse(throttle.ready(0L, 40L), "throttle with no offset fired before its first interval elapsed");
        assertFalse(throttle.ready(39L, 40L), "throttle fired before its interval elapsed");
        assertTrue(throttle.ready(40L, 40L), "throttle did not fire exactly at its interval");
    }

    @Test
    void doesNotAccumulateReadyChecksIntoALongerCooldown() {
        TickThrottle throttle = new TickThrottle();

        assertTrue(throttle.ready(40L, 40L));
        assertFalse(throttle.ready(79L, 40L), "throttle imposed a longer wait after a successful check");
        assertTrue(throttle.ready(80L, 40L), "throttle's interval grew after repeated ready checks");
    }

    @Test
    void initialOffsetStaggersTheFirstReadyTick() {
        TickThrottle offset = new TickThrottle(25L);

        assertFalse(offset.ready(0L, 40L), "offset throttle fired before its staggered start");
        assertFalse(offset.ready(14L, 40L), "offset throttle fired before its staggered start");
        assertTrue(offset.ready(15L, 40L), "offset throttle did not fire once its staggered start elapsed");
    }
}
