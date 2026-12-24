package com.dorosz.dropzone.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DefeatRecoveryTest {
    @Test
    void aCompanionWithAHomeWaitsOneMinuteAndOneWithoutWaitsTwo() {
        assertEquals(20 * 60, DefeatRecovery.SUMMON_WAIT_WITH_HOME_TICKS);
        assertEquals(20 * 120, DefeatRecovery.SUMMON_WAIT_WITHOUT_HOME_TICKS);
    }

    @Test
    void theHomeTipPromisesHalfTheTimeSoTheHomeWaitIsHalfTheOther() {
        assertEquals(DefeatRecovery.SUMMON_WAIT_WITHOUT_HOME_TICKS, 2 * DefeatRecovery.SUMMON_WAIT_WITH_HOME_TICKS);
    }

    @Test
    void theClockShowsMinutesAndTwoDigitSeconds() {
        assertEquals("1:00", DefeatRecovery.clock(DefeatRecovery.SUMMON_WAIT_WITH_HOME_TICKS));
        assertEquals("2:00", DefeatRecovery.clock(DefeatRecovery.SUMMON_WAIT_WITHOUT_HOME_TICKS));
        assertEquals("1:42", DefeatRecovery.clock(102 * 20));
        assertEquals("0:42", DefeatRecovery.clock(42 * 20));
        assertEquals("0:05", DefeatRecovery.clock(5 * 20));
    }

    @Test
    void theClockRoundsAStartedSecondUpAndNeverGoesBelowZero() {
        assertEquals("0:01", DefeatRecovery.clock(1));
        assertEquals("0:01", DefeatRecovery.clock(20));
        assertEquals("0:02", DefeatRecovery.clock(21));
        assertEquals("0:00", DefeatRecovery.clock(0));
        assertEquals("0:00", DefeatRecovery.clock(-50));
    }

    @Test
    void theWaitCountsDownToZeroAndStaysThere() {
        assertEquals(1200L, DefeatRecovery.ticksUntilSummon(5000L, 3800L));
        assertEquals(0L, DefeatRecovery.ticksUntilSummon(5000L, 5000L));
        assertEquals(0L, DefeatRecovery.ticksUntilSummon(5000L, 9000L));
        assertEquals(0L, DefeatRecovery.ticksUntilSummon(0L, 9000L));
    }

    @Test
    void recoveringAtHomeLocksSummonWithoutSendingTheCompanionAway() {
        DefeatRecovery recovery = new DefeatRecovery();
        recovery.recoverAtHome(1000L, DefeatRecovery.SUMMON_WAIT_WITH_HOME_TICKS);
        assertFalse(recovery.isAway());
        assertEquals(1000L + DefeatRecovery.SUMMON_WAIT_WITH_HOME_TICKS, recovery.summonReadyAt());
    }

    @Test
    void goingAwayLastsUntilTheCompanionComesBackEvenAfterTheWaitIsOver() {
        DefeatRecovery recovery = new DefeatRecovery();
        recovery.goAway(1000L, DefeatRecovery.SUMMON_WAIT_WITHOUT_HOME_TICKS);
        assertTrue(recovery.isAway());
        assertEquals(1000L + DefeatRecovery.SUMMON_WAIT_WITHOUT_HOME_TICKS, recovery.summonReadyAt());
        assertEquals(0L, DefeatRecovery.ticksUntilSummon(recovery.summonReadyAt(), 99_999L));
        assertTrue(recovery.isAway());
        recovery.comeBack();
        assertFalse(recovery.isAway());
    }

    @Test
    void aSecondDefeatAtHomeAfterGoingAwayIsNoLongerAway() {
        DefeatRecovery recovery = new DefeatRecovery();
        recovery.goAway(1000L, DefeatRecovery.SUMMON_WAIT_WITHOUT_HOME_TICKS);
        recovery.comeBack();
        recovery.recoverAtHome(9000L, DefeatRecovery.SUMMON_WAIT_WITH_HOME_TICKS);
        assertFalse(recovery.isAway());
        assertEquals(9000L + DefeatRecovery.SUMMON_WAIT_WITH_HOME_TICKS, recovery.summonReadyAt());
    }
}
