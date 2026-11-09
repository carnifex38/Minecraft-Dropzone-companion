package com.dorosz.dropzone.social.notice;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.entity.Attentiveness;
import com.dorosz.dropzone.social.RelationshipTier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoticePlannerTest {
    private static final double LOWEST_NOISE = 0.0D;
    private static final double NEUTRAL_NOISE = 0.5D;
    private static final double HIGHEST_NOISE = 1.0D;
    private static final long THREE_DAYS = 3L * NoticePlanner.LONG_ABSENCE_TICKS;
    private static final long BRIEF_ABSENCE = 6000L;

    private static NoticePlan plan(NoticeSituation situation, double noise) {
        return NoticePlanner.plan(situation, () -> noise);
    }

    private static NoticeSituation morning(RelationshipTier tier, Attentiveness attentiveness, long daysSinceSpoken, int linesToday) {
        return NoticeSituation.morning(tier, attentiveness, daysSinceSpoken, linesToday);
    }

    @Test
    void aStrangerNeverNoticesAnything() {
        for (double noise : new double[] {LOWEST_NOISE, NEUTRAL_NOISE, HIGHEST_NOISE}) {
            for (Attentiveness attentiveness : Attentiveness.values()) {
                assertEquals(NoticeLevel.SILENT,
                        plan(NoticeSituation.returning(RelationshipTier.STRANGER, attentiveness, THREE_DAYS, 0L, 0), noise).level());
                assertEquals(NoticeLevel.SILENT, plan(morning(RelationshipTier.STRANGER, attentiveness, 50L, 0), noise).level());
                assertEquals(NoticeLevel.SILENT,
                        plan(NoticeSituation.bedtime(RelationshipTier.STRANGER, attentiveness, 5000, 50L, 0), noise).level());
            }
        }
    }

    @Test
    void anAbsenceBelowTheMinimumIsNotAnAbsence() {
        NoticeSituation shortTrip = NoticeSituation.returning(
                RelationshipTier.BONDED, Attentiveness.ATTENTIVE, NoticePlanner.MINIMUM_ABSENCE_TICKS - 1L, 0L, 0);

        assertEquals(NoticePlan.SILENT, plan(shortTrip, HIGHEST_NOISE));
    }

    @Test
    void anAcquaintanceOnlyGreetsAfterALongAbsence() {
        NoticeSituation brief = NoticeSituation.returning(
                RelationshipTier.ACQUAINTANCE, Attentiveness.ATTENTIVE, BRIEF_ABSENCE, 0L, 0);
        NoticeSituation longAbsence = NoticeSituation.returning(
                RelationshipTier.ACQUAINTANCE, Attentiveness.ATTENTIVE, 5L * NoticePlanner.LONG_ABSENCE_TICKS, 0L, 0);

        assertEquals(NoticeLevel.SILENT, plan(brief, HIGHEST_NOISE).level());
        assertTrue(plan(longAbsence, HIGHEST_NOISE).level().isSpoken(), "an acquaintance ignored its owner after five days away");
    }

    @Test
    void aReservedCompanionOnlyGreetsALongAbsence() {
        NoticeSituation brief = NoticeSituation.returning(RelationshipTier.BONDED, Attentiveness.RESERVED, BRIEF_ABSENCE, 0L, 0);
        NoticeSituation longAbsence = NoticeSituation.returning(RelationshipTier.BONDED, Attentiveness.RESERVED, THREE_DAYS, 0L, 0);

        assertEquals(NoticeLevel.SILENT, plan(brief, HIGHEST_NOISE).level());
        assertEquals(NoticeLevel.SILENT, plan(morning(RelationshipTier.BONDED, Attentiveness.RESERVED, 50L, 0), HIGHEST_NOISE).level());
        assertTrue(plan(longAbsence, NEUTRAL_NOISE).level().isSpoken(), "a reserved, bonded companion ignored three days away");
    }

    @Test
    void aLongAbsenceNamesHowLongItWas() {
        NoticePlan plan = plan(NoticeSituation.returning(RelationshipTier.BONDED, Attentiveness.NORMAL, THREE_DAYS, 0L, 0), HIGHEST_NOISE);

        assertEquals(NoticePlanner.RETURN_LONG_KEY, plan.triggerKey());
        assertEquals("three days", plan.detail());
    }

    @Test
    void aBriefReturnUsesItsOwnKeyAndNeedsNoDetail() {
        NoticePlan plan = plan(NoticeSituation.returning(RelationshipTier.BONDED, Attentiveness.ATTENTIVE, BRIEF_ABSENCE, 1500L, 0), HIGHEST_NOISE);

        assertEquals(NoticePlanner.RETURN_BRIEF_KEY, plan.triggerKey());
        assertEquals("", plan.detail());
    }

    @Test
    void onlyAVeryLongAbsenceCanReachTheChatLevel() {
        NoticeSituation fiveDays = NoticeSituation.returning(
                RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 5L * NoticePlanner.LONG_ABSENCE_TICKS, 0L, 0);
        NoticeSituation unusualBriefTrip = NoticeSituation.returning(
                RelationshipTier.BONDED, Attentiveness.ATTENTIVE, BRIEF_ABSENCE, 1500L, 0);

        assertEquals(NoticeLevel.BUBBLE_AND_CHAT, plan(fiveDays, HIGHEST_NOISE).level());
        assertEquals(NoticeLevel.BUBBLE, plan(unusualBriefTrip, HIGHEST_NOISE).level(),
                "a brief return reached the chat log");
    }

    @Test
    void morningAndBedtimeNeverReachTheChatLevel() {
        assertEquals(NoticeLevel.BUBBLE,
                plan(morning(RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 100L, 0), HIGHEST_NOISE).level());
        assertEquals(NoticeLevel.BUBBLE,
                plan(NoticeSituation.bedtime(RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 6000, 100L, 0), HIGHEST_NOISE).level());
    }

    @Test
    void theDailyLineCapTurnsFurtherSpeechIntoAGlance() {
        NoticeSituation atTheCap = morning(RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 10L, NoticePlanner.dailyLineCap(Attentiveness.ATTENTIVE));
        NoticeSituation belowTheCap = morning(RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 10L, NoticePlanner.dailyLineCap(Attentiveness.ATTENTIVE) - 1);

        assertEquals(NoticeLevel.GLANCE, plan(atTheCap, HIGHEST_NOISE).level());
        assertTrue(plan(belowTheCap, HIGHEST_NOISE).level().isSpoken(), "the cap bit before it was reached");
    }

    @Test
    void speakingEarlierTodayLowersTheOddsOfSpeakingAgain() {
        NoticeLevel fresh = plan(morning(RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 3L, 0), NEUTRAL_NOISE).level();
        NoticeLevel weary = plan(morning(RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 3L, 3), NEUTRAL_NOISE).level();

        assertTrue(weary.compareTo(fresh) < 0, "three lines already today did not lower the next one: " + fresh + " then " + weary);
    }

    @Test
    void moreAttentivenessNeverLowersTheLevel() {
        for (RelationshipTier tier : RelationshipTier.values()) {
            NoticeLevel reserved = plan(morning(tier, Attentiveness.RESERVED, 3L, 0), NEUTRAL_NOISE).level();
            NoticeLevel normal = plan(morning(tier, Attentiveness.NORMAL, 3L, 0), NEUTRAL_NOISE).level();
            NoticeLevel attentive = plan(morning(tier, Attentiveness.ATTENTIVE, 3L, 0), NEUTRAL_NOISE).level();
            assertTrue(reserved.compareTo(normal) <= 0 && normal.compareTo(attentive) <= 0,
                    tier + " went " + reserved + ", " + normal + ", " + attentive);
        }
    }

    @Test
    void aCloserBondNeverLowersTheLevel() {
        NoticeLevel previous = NoticeLevel.SILENT;
        for (RelationshipTier tier : RelationshipTier.values()) {
            NoticeLevel level = plan(morning(tier, Attentiveness.ATTENTIVE, 3L, 0), NEUTRAL_NOISE).level();
            assertTrue(level.compareTo(previous) >= 0, tier + " noticed less than a more distant bond");
            previous = level;
        }
    }

    @Test
    void anUnusualAbsenceIsNoticedMoreThanARoutineOne() {
        NoticeLevel routine = plan(
                NoticeSituation.returning(RelationshipTier.BONDED, Attentiveness.ATTENTIVE, BRIEF_ABSENCE, BRIEF_ABSENCE, 0), NEUTRAL_NOISE).level();
        NoticeLevel unusual = plan(
                NoticeSituation.returning(RelationshipTier.BONDED, Attentiveness.ATTENTIVE, BRIEF_ABSENCE, BRIEF_ABSENCE / 4L, 0), NEUTRAL_NOISE).level();

        assertTrue(unusual.compareTo(routine) > 0, "a trip four times longer than usual was noticed like a routine one: " + routine + " then " + unusual);
    }

    @Test
    void aLateBedtimeIsNoticedMoreThanAnEarlyOne() {
        NoticeLevel early = plan(NoticeSituation.bedtime(RelationshipTier.BONDED, Attentiveness.ATTENTIVE, -3000, 2L, 0), NEUTRAL_NOISE).level();
        NoticeLevel late = plan(NoticeSituation.bedtime(RelationshipTier.BONDED, Attentiveness.ATTENTIVE, 3000, 2L, 0), NEUTRAL_NOISE).level();

        assertTrue(late.compareTo(early) > 0, "going to bed 3000 ticks late was noticed like going early: " + early + " then " + late);
    }

    @Test
    void aLongEnoughDroughtGuaranteesAMorningLineEvenForTheQuietestAllowedSetting() {
        NoticePlan plan = plan(morning(RelationshipTier.FRIEND, Attentiveness.NORMAL, 40L, 0), LOWEST_NOISE);

        assertTrue(plan.level().isSpoken(), "forty days without a morning line and a friend still said nothing");
    }

    @Test
    void theDayAfterAMorningLineNeverSpeaksAgainWhateverTheNoise() {
        for (RelationshipTier tier : RelationshipTier.values()) {
            for (Attentiveness attentiveness : Attentiveness.values()) {
                assertFalse(plan(morning(tier, attentiveness, 1L, 0), HIGHEST_NOISE).level().isSpoken(),
                        tier + " " + attentiveness + " greeted the morning right after greeting the last one");
            }
        }
    }

    @Test
    void theFirstHalfOfTheDayIsDaytimeAndTheSecondHalfIsNot() {
        assertTrue(NoticePlanner.isDaytime(0L));
        assertTrue(NoticePlanner.isDaytime(24000L * 7L + 11999L));
        assertFalse(NoticePlanner.isDaytime(12000L));
        assertFalse(NoticePlanner.isDaytime(24000L * 3L + 18000L));
        assertEquals(3L, NoticePlanner.dayIndex(24000L * 3L + 18000L));
    }

    @Test
    void theSameSituationAndNoiseAlwaysPlanTheSameThing() {
        NoticeSituation situation = NoticeSituation.bedtime(RelationshipTier.CLOSE, Attentiveness.ATTENTIVE, 1000, 4L, 1);

        assertEquals(plan(situation, 0.37D), plan(situation, 0.37D));
    }
}
