package com.dorosz.dropzone.client.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanionListRefreshClockTest {
    private static int ticksUntilNextRequest(CompanionListRefreshClock clock) {
        for (int tick = 1; tick <= 1000; tick++) {
            if (clock.tick()) {
                return tick;
            }
        }
        return -1;
    }

    @Test
    void theListIsAskedForOnceASecondWhileTheWindowIsOpen() {
        CompanionListRefreshClock clock = new CompanionListRefreshClock();
        int requests = 0;
        for (int tick = 0; tick < 5 * CompanionListRefreshClock.INTERVAL_TICKS; tick++) {
            if (clock.tick()) {
                requests++;
            }
        }
        assertEquals(5, requests);
        assertEquals(20, CompanionListRefreshClock.INTERVAL_TICKS);
    }

    @Test
    void theFirstRefreshWaitsForAFullIntervalBecauseTheWindowAskedWhenItOpened() {
        CompanionListRefreshClock clock = new CompanionListRefreshClock();
        for (int tick = 1; tick < CompanionListRefreshClock.INTERVAL_TICKS; tick++) {
            assertFalse(clock.tick(), "asked too early at tick " + tick);
        }
        assertTrue(clock.tick());
    }

    @Test
    void aSummonOrSendHomeBringsTheNextRefreshForwardThenTheCadenceReturnsToNormal() {
        CompanionListRefreshClock clock = new CompanionListRefreshClock();
        for (int tick = 0; tick < 3; tick++) {
            clock.tick();
        }
        clock.requestSoon();
        assertEquals(CompanionListRefreshClock.AFTER_COMMAND_TICKS, ticksUntilNextRequest(clock));
        assertEquals(CompanionListRefreshClock.INTERVAL_TICKS, ticksUntilNextRequest(clock));
    }

    @Test
    void aRefreshAlreadyDueSoonerIsNeverPushedBack() {
        CompanionListRefreshClock clock = new CompanionListRefreshClock();
        for (int tick = 0; tick < CompanionListRefreshClock.INTERVAL_TICKS - 2; tick++) {
            clock.tick();
        }
        clock.requestSoon();
        assertEquals(2, ticksUntilNextRequest(clock));
    }
}
