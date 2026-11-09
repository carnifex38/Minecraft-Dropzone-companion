package com.dorosz.dropzone.social.notice;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NoticeLedgerTest {
    @Test
    void aFreshLedgerKnowsNothing() {
        NoticeLedger ledger = new NoticeLedger();

        assertEquals(NoticeLedger.UNKNOWN, ledger.lastPresentTick());
        assertEquals(0L, ledger.usualAbsenceTicks());
        assertEquals(0, ledger.bedtimeLatenessTicks(15000L), "an unknown usual bedtime made a bedtime look late");
        assertEquals(0L, ledger.daysSinceLastSpoken(NoticeMoment.MORNING, 40L), "a moment never evaluated already has a drought");
        assertEquals(Long.MAX_VALUE, ledger.ticksSinceFired(NoticeMoment.RETURN, 5L));
        assertEquals(0, ledger.linesOn(0L));
    }

    @Test
    void theDroughtCountsFromTheFirstEvaluationUntilSomethingIsSpoken() {
        NoticeLedger ledger = new NoticeLedger();

        ledger.markEvaluated(NoticeMoment.MORNING, 10L);

        assertEquals(0L, ledger.daysSinceLastSpoken(NoticeMoment.MORNING, 10L));
        assertEquals(6L, ledger.daysSinceLastSpoken(NoticeMoment.MORNING, 16L));
        ledger.markSpoken(NoticeMoment.MORNING, 16L, 384000L);
        assertEquals(2L, ledger.daysSinceLastSpoken(NoticeMoment.MORNING, 18L));
    }

    @Test
    void theUsualAbsenceIsARunningAverageThatWeighsNewTripsAThird() {
        NoticeLedger ledger = new NoticeLedger();

        ledger.recordAbsence(10000L);
        ledger.recordAbsence(20000L);

        assertEquals(13000L, ledger.usualAbsenceTicks());
    }

    @Test
    void latenessIsMeasuredAgainstTheRunningUsualBedtime() {
        NoticeLedger ledger = new NoticeLedger();

        ledger.recordBedtime(14000L);

        assertEquals(1500, ledger.bedtimeLatenessTicks(15500L));
        assertEquals(-2000, ledger.bedtimeLatenessTicks(12000L));
    }

    @Test
    void aLedgerSurvivesBeingSavedAndRestored() {
        NoticeLedger source = new NoticeLedger();
        source.markPresent(123456L);
        source.recordAbsence(8000L);
        source.recordBedtime(14100L);
        source.markEvaluated(NoticeMoment.MORNING, 7L);
        source.markEvaluated(NoticeMoment.BEDTIME, 6L);
        source.markSpoken(NoticeMoment.MORNING, 7L, 170000L);
        source.markGlanced(NoticeMoment.RETURN, 171000L);

        NoticeLedger restored = new NoticeLedger();
        restored.restore(source.toArray());

        assertArrayEquals(source.toArray(), restored.toArray());
        assertEquals(1, restored.linesOn(7L));
        assertEquals(123456L, restored.lastPresentTick());
    }

    @Test
    void aSavedArrayOfTheWrongLengthRestoresAFreshLedger() {
        NoticeLedger ledger = new NoticeLedger();
        ledger.markPresent(500L);

        ledger.restore(new long[] {1L, 2L, 3L});

        assertEquals(NoticeLedger.UNKNOWN, ledger.lastPresentTick());
        assertEquals(0L, ledger.usualAbsenceTicks());
    }

    @Test
    void nonsenseInASavedArrayIsClampedInsteadOfTrusted() {
        long[] junk = new long[new NoticeLedger().toArray().length];
        Arrays.fill(junk, Long.MIN_VALUE);
        junk[4] = Long.MAX_VALUE;
        NoticeLedger ledger = new NoticeLedger();

        ledger.restore(junk);

        assertEquals(NoticeLedger.UNKNOWN, ledger.lastPresentTick());
        assertEquals(0L, ledger.usualAbsenceTicks());
        assertEquals(0, ledger.bedtimeLatenessTicks(1L), "a junk bedtime was trusted");
        assertEquals(Long.MAX_VALUE, ledger.ticksSinceFired(NoticeMoment.RETURN, 10L));
    }

    @Test
    void resettingForgetsEverything() {
        NoticeLedger ledger = new NoticeLedger();
        ledger.markPresent(5L);
        ledger.recordAbsence(5000L);
        ledger.markSpoken(NoticeMoment.RETURN, 1L, 90L);

        ledger.reset();

        assertArrayEquals(new NoticeLedger().toArray(), ledger.toArray());
    }
}
