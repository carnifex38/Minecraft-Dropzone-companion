package com.dorosz.dropzone.social;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PassiveBondTest {
    private static final int INTERVAL = 40;
    private static final long START = 3 * PassiveBond.WINDOW_TICKS + 10;
    private static final int PASSES_PER_WINDOW = (int) (PassiveBond.WINDOW_TICKS / INTERVAL);

    private static int runTogether(PassiveBond bond, long from, int passes) {
        int earned = 0;
        long now = from;
        for (int index = 0; index < passes; index++) {
            earned += bond.pass(now, true);
            now += INTERVAL;
        }
        return earned;
    }

    private static PassiveBond.Circumstances circumstances(boolean following, boolean asleep, boolean alive, boolean spectating, double blocks) {
        return new PassiveBond.Circumstances(following, asleep, alive, spectating, blocks * blocks);
    }

    @Test
    void aFollowingAwakeCompanionWithALivingNearbyOwnerIsTogether() {
        assertTrue(circumstances(true, false, true, false, 3).together());
        assertTrue(circumstances(true, false, true, false, PassiveBond.MAX_DISTANCE_BLOCKS).together());
    }

    @Test
    void eachBrokenConditionOnItsOwnMeansNotTogether() {
        assertFalse(circumstances(false, false, true, false, 3).together());
        assertFalse(circumstances(true, true, true, false, 3).together());
        assertFalse(circumstances(true, false, false, false, 3).together());
        assertFalse(circumstances(true, false, true, true, 3).together());
        assertFalse(circumstances(true, false, true, false, PassiveBond.MAX_DISTANCE_BLOCKS + 0.5).together());
    }

    @Test
    void theFirstPassOnlyStartsTheClock() {
        PassiveBond bond = new PassiveBond();
        assertEquals(0, bond.pass(START, true));
        assertEquals(0L, bond.toArray()[2]);
    }

    @Test
    void oneMinuteTogetherEarnsOnePoint() {
        PassiveBond bond = new PassiveBond();
        int passesForOneMinute = PassiveBond.TICKS_PER_POINT / INTERVAL;
        assertEquals(0, runTogether(bond, START, passesForOneMinute));
        assertEquals(1, bond.pass(START + (long) passesForOneMinute * INTERVAL, true));
    }

    @Test
    void theRemainderCarriesToTheNextPoint() {
        PassiveBond bond = new PassiveBond();
        assertEquals(1, runTogether(bond, START, 40));
        assertEquals(360L, bond.toArray()[2]);
        long next = START + 40L * INTERVAL;
        assertEquals(0, runTogether(bond, next, 20));
        assertEquals(1, bond.pass(next + 20L * INTERVAL, true));
    }

    @Test
    void aLongGapCountsAsNoMoreThanTheCap() {
        PassiveBond bond = new PassiveBond();
        bond.pass(START, true);
        assertEquals(0, bond.pass(START + 100_000L, true));
        assertEquals(PassiveBond.MAX_ELAPSED_TICKS, bond.toArray()[2]);
    }

    @Test
    void aClockThatRunsBackwardsAddsNothing() {
        PassiveBond bond = new PassiveBond();
        bond.pass(START, true);
        bond.pass(START - 500L, true);
        assertEquals(0L, bond.toArray()[2]);
    }

    @Test
    void aPassThatIsNotTogetherEarnsNothingAndKeepsWhatWasAccrued() {
        PassiveBond bond = new PassiveBond();
        runTogether(bond, START, 10);
        long accruedBefore = bond.toArray()[2];
        long now = START + 10L * INTERVAL;
        for (int index = 0; index < 100; index++) {
            assertEquals(0, bond.pass(now, false));
            now += INTERVAL;
        }
        assertEquals(accruedBefore, bond.toArray()[2]);
    }

    @Test
    void timeApartIsNotPaidBackWhenTheCompanionIsTogetherAgain() {
        PassiveBond bond = new PassiveBond();
        runTogether(bond, START, 10);
        long accruedBefore = bond.toArray()[2];
        bond.pass(START + 10_000L, false);
        bond.pass(START + 10_000L + INTERVAL, true);
        assertEquals(accruedBefore + INTERVAL, bond.toArray()[2]);
    }

    @Test
    void aWindowStopsAtTwelvePoints() {
        PassiveBond bond = new PassiveBond();
        long windowStart = 4 * PassiveBond.WINDOW_TICKS;
        assertEquals(PassiveBond.POINTS_PER_WINDOW, runTogether(bond, windowStart, PASSES_PER_WINDOW - 2));
        long lastSecondOfTheWindow = windowStart + PassiveBond.WINDOW_TICKS - 1;
        assertEquals(0, bond.pass(lastSecondOfTheWindow, true));
        assertEquals(PassiveBond.POINTS_PER_WINDOW, bond.toArray()[1]);
        assertEquals(0L, bond.toArray()[2]);
    }

    @Test
    void theAllowanceComesBackWhenTheWindowChanges() {
        PassiveBond bond = new PassiveBond();
        long windowStart = 4 * PassiveBond.WINDOW_TICKS;
        runTogether(bond, windowStart, PASSES_PER_WINDOW - 2);
        long nextWindow = windowStart + PassiveBond.WINDOW_TICKS;
        assertEquals(2, runTogether(bond, nextWindow, 2 * PassiveBond.TICKS_PER_POINT / INTERVAL + 2));
        assertEquals(2L, bond.toArray()[1]);
        assertEquals(5L, bond.toArray()[0]);
    }

    @Test
    void timeAloneReachesAFriendInThirteenWindows() {
        PassiveBond bond = new PassiveBond();
        int total = 0;
        long now = 10 * PassiveBond.WINDOW_TICKS;
        long end = now + 13 * PassiveBond.WINDOW_TICKS;
        while (now < end) {
            total += bond.pass(now, true);
            now += INTERVAL;
        }
        assertTrue(total >= 150, "13 windows of time together should reach 150 points but reached " + total);
        assertTrue(total <= 13 * PassiveBond.POINTS_PER_WINDOW);
    }

    @Test
    void anUntouchedStateIsFreshAndAWorkedOneIsNot() {
        PassiveBond bond = new PassiveBond();
        assertTrue(bond.isFresh());
        runTogether(bond, START, 3);
        assertFalse(bond.isFresh());
        bond.reset();
        assertTrue(bond.isFresh());
    }

    @Test
    void saveAndLoadRoundTrip() {
        PassiveBond original = new PassiveBond();
        runTogether(original, START, 40);
        long[] saved = original.toArray();
        PassiveBond restored = new PassiveBond();
        restored.restore(saved);
        assertArrayEquals(saved, restored.toArray());
    }

    @Test
    void aLoadedStateStartsItsClockAfresh() {
        PassiveBond original = new PassiveBond();
        runTogether(original, START, 3);
        PassiveBond restored = new PassiveBond();
        restored.restore(original.toArray());
        long accrued = restored.toArray()[2];
        assertEquals(0, restored.pass(START + 5_000L, true));
        assertEquals(accrued, restored.toArray()[2]);
    }

    @Test
    void aMissingOrDamagedTagLoadsAsZeros() {
        PassiveBond bond = new PassiveBond();
        runTogether(bond, START, 5);
        bond.restore(new long[0]);
        assertTrue(bond.isFresh());
        runTogether(bond, START, 5);
        bond.restore(null);
        assertTrue(bond.isFresh());
        runTogether(bond, START, 5);
        bond.restore(new long[] {1L, 2L});
        assertTrue(bond.isFresh());
    }

    @Test
    void outOfRangeSavedValuesAreClamped() {
        PassiveBond bond = new PassiveBond();
        bond.restore(new long[] {5L, 999L, 999_999L});
        long[] saved = bond.toArray();
        assertEquals(5L, saved[0]);
        assertEquals(PassiveBond.POINTS_PER_WINDOW, saved[1]);
        assertEquals(PassiveBond.TICKS_PER_POINT - 1, saved[2]);
        bond.restore(new long[] {5L, -3L, -9L});
        assertEquals(0L, bond.toArray()[1]);
        assertEquals(0L, bond.toArray()[2]);
    }
}
