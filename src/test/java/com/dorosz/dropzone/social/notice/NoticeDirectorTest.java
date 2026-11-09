package com.dorosz.dropzone.social.notice;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.entity.Attentiveness;
import com.dorosz.dropzone.social.RelationshipTier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoticeDirectorTest {
    private static final double HIGHEST_NOISE = 1.0D;
    private static final long THREE_DAYS = 3L * NoticePlanner.LONG_ABSENCE_TICKS;

    private static NoticePlan returning(NoticeLedger ledger, long absence, long now, long day) {
        return NoticeDirector.decideReturn(ledger, RelationshipTier.BONDED, Attentiveness.ATTENTIVE, absence, now, day, () -> HIGHEST_NOISE);
    }

    @Test
    void anAbsenceBelowTheMinimumIsIgnoredEvenForTheRunningAverage() {
        NoticeLedger ledger = new NoticeLedger();

        NoticePlan plan = returning(ledger, NoticePlanner.MINIMUM_ABSENCE_TICKS - 1L, 5000L, 0L);

        assertEquals(NoticePlan.SILENT, plan);
        assertEquals(0L, ledger.usualAbsenceTicks(), "a trip to the well taught the companion what a usual trip is");
    }

    @Test
    void theNoveltyOfAnAbsenceIsJudgedAgainstTheAverageBeforeItJoinsTheAverage() {
        NoticeLedger ledger = new NoticeLedger();
        ledger.recordAbsence(3000L);

        NoticePlan unusual = returning(ledger, 12000L, 50000L, 2L);

        assertTrue(unusual.level().isSpoken(), "a trip four times the usual length was not noticed");
        assertTrue(ledger.usualAbsenceTicks() > 3000L, "the longer trip did not move the average");
    }

    @Test
    void aSecondReturnInsideTheCooldownIsSilent() {
        NoticeLedger ledger = new NoticeLedger();
        NoticePlan first = returning(ledger, THREE_DAYS, 100000L, 4L);
        NoticeDirector.commit(ledger, NoticeMoment.RETURN, first.level(), 4L, 100000L);

        NoticePlan tooSoon = returning(ledger, 3000L, 100000L + NoticeDirector.RETURN_COOLDOWN_TICKS - 1L, 4L);
        NoticePlan afterTheCooldown = returning(ledger, 3000L, 100000L + NoticeDirector.RETURN_COOLDOWN_TICKS, 4L);

        assertEquals(NoticePlan.SILENT, tooSoon);
        assertNotEquals(NoticePlan.SILENT, afterTheCooldown);
    }

    @Test
    void aMorningIsEvaluatedOnlyOncePerDay() {
        NoticeLedger ledger = new NoticeLedger();

        NoticeDirector.decideMorning(ledger, RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 5L, () -> HIGHEST_NOISE);
        NoticePlan again = NoticeDirector.decideMorning(ledger, RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 5L, () -> HIGHEST_NOISE);

        assertEquals(NoticePlan.SILENT, again, "the same morning was rolled twice");
        assertFalse(ledger.wasEvaluatedOn(NoticeMoment.MORNING, 6L), "tomorrow's morning was used up in advance");
        NoticeDirector.decideMorning(ledger, RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 6L, () -> HIGHEST_NOISE);
        assertTrue(ledger.wasEvaluatedOn(NoticeMoment.MORNING, 6L), "the next morning was never rolled");
    }

    @Test
    void bedtimeIsJudgedAgainstThePreviousUsualBedtimeBeforeItJoinsIt() {
        NoticeLedger ledger = new NoticeLedger();
        NoticeDirector.decideBedtime(ledger, RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 13000L, 0L, () -> HIGHEST_NOISE);

        assertEquals(3000, ledger.bedtimeLatenessTicks(16000L), "the usual bedtime was not remembered");
        NoticeDirector.decideBedtime(ledger, RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 16000L, 1L, () -> HIGHEST_NOISE);
        assertTrue(ledger.bedtimeLatenessTicks(16000L) < 3000, "a late night did not move the usual bedtime");
    }

    @Test
    void aBedtimeIsEvaluatedOnlyOncePerDay() {
        NoticeLedger ledger = new NoticeLedger();

        NoticeDirector.decideBedtime(ledger, RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 13000L, 7L, () -> HIGHEST_NOISE);
        long usualAfterFirst = ledger.bedtimeLatenessTicks(20000L);
        NoticePlan again = NoticeDirector.decideBedtime(ledger, RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 15000L, 7L, () -> HIGHEST_NOISE);

        assertEquals(NoticePlan.SILENT, again);
        assertEquals(usualAfterFirst, ledger.bedtimeLatenessTicks(20000L), "getting back into bed the same night moved the usual bedtime");
    }

    @Test
    void committingASpokenLineCountsItAndStartsTheCooldown() {
        NoticeLedger ledger = new NoticeLedger();

        NoticeDirector.commit(ledger, NoticeMoment.MORNING, NoticeLevel.BUBBLE, 9L, 216000L);

        assertEquals(1, ledger.linesOn(9L));
        assertEquals(0L, ledger.daysSinceLastSpoken(NoticeMoment.MORNING, 9L));
        assertEquals(1L, ledger.daysSinceLastSpoken(NoticeMoment.MORNING, 10L));
        assertEquals(0L, ledger.ticksSinceFired(NoticeMoment.MORNING, 216000L));
    }

    @Test
    void committingAGlanceStartsTheCooldownWithoutCountingALine() {
        NoticeLedger ledger = new NoticeLedger();

        NoticeDirector.commit(ledger, NoticeMoment.RETURN, NoticeLevel.GLANCE, 2L, 50000L);

        assertEquals(0, ledger.linesOn(2L));
        assertEquals(0L, ledger.ticksSinceFired(NoticeMoment.RETURN, 50000L));
        assertEquals(Long.MAX_VALUE, ledger.ticksSinceFired(NoticeMoment.MORNING, 50000L), "a return glance started the morning cooldown");
    }

    @Test
    void committingASilentPlanChangesNothing() {
        NoticeLedger ledger = new NoticeLedger();

        NoticeDirector.commit(ledger, NoticeMoment.MORNING, NoticeLevel.SILENT, 1L, 100L);

        assertEquals(Long.MAX_VALUE, ledger.ticksSinceFired(NoticeMoment.MORNING, 100L));
        assertEquals(0, ledger.linesOn(1L));
    }

    @Test
    void theLineCountStartsOverOnANewDay() {
        NoticeLedger ledger = new NoticeLedger();
        NoticeDirector.commit(ledger, NoticeMoment.MORNING, NoticeLevel.BUBBLE, 3L, 72000L);
        NoticeDirector.commit(ledger, NoticeMoment.RETURN, NoticeLevel.BUBBLE, 3L, 80000L);

        assertEquals(2, ledger.linesOn(3L));
        assertEquals(0, ledger.linesOn(4L));
    }
}
