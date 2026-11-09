package com.dorosz.dropzone.social.notice;

import java.util.Random;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.entity.Attentiveness;
import com.dorosz.dropzone.social.RelationshipTier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoticeSimulationTest {
    private static final long DAY = 24000L;
    private static final long[][] TRIPS = {{500L, 3500L}, {4500L, 10500L}, {11000L, 13400L}};
    private static final long BEDTIME = 13600L;
    private static final int DAYS = 300;
    private static final long[] SEEDS = {7L, 21L, 99L};

    private record Tally(
            int morningSpoken, int morningGlance, int returnSpoken, int returnGlance,
            int bedtimeSpoken, int bedtimeGlance, int busiestDay, int backToBackMornings, int days
    ) {
        double per10Days(int count) {
            return count * 10.0D / this.days;
        }
    }

    private static Tally simulate(RelationshipTier tier, Attentiveness attentiveness) {
        int morningSpoken = 0;
        int morningGlance = 0;
        int returnSpoken = 0;
        int returnGlance = 0;
        int bedtimeSpoken = 0;
        int bedtimeGlance = 0;
        int busiestDay = 0;
        int backToBackMornings = 0;
        for (long seed : SEEDS) {
            NoticeLedger ledger = new NoticeLedger();
            Random random = new Random(seed);
            boolean spokeYesterdayMorning = false;
            for (int day = 0; day < DAYS; day++) {
                long dayStart = day * DAY;
                int spokenToday = 0;

                NoticePlan morning = NoticeDirector.decideMorning(ledger, tier, attentiveness, day, random::nextDouble);
                NoticeDirector.commit(ledger, NoticeMoment.MORNING, morning.level(), day, dayStart);
                boolean spokeMorning = morning.level().isSpoken();
                morningSpoken += spokeMorning ? 1 : 0;
                morningGlance += morning.level() == NoticeLevel.GLANCE ? 1 : 0;
                spokenToday += spokeMorning ? 1 : 0;
                backToBackMornings += spokeMorning && spokeYesterdayMorning ? 1 : 0;
                spokeYesterdayMorning = spokeMorning;

                for (long[] trip : TRIPS) {
                    long returned = dayStart + trip[1];
                    NoticePlan plan = NoticeDirector.decideReturn(
                            ledger, tier, attentiveness, trip[1] - trip[0], returned, day, random::nextDouble);
                    NoticeDirector.commit(ledger, NoticeMoment.RETURN, plan.level(), day, returned);
                    returnSpoken += plan.level().isSpoken() ? 1 : 0;
                    returnGlance += plan.level() == NoticeLevel.GLANCE ? 1 : 0;
                    spokenToday += plan.level().isSpoken() ? 1 : 0;
                }

                NoticePlan bedtime = NoticeDirector.decideBedtime(
                        ledger, tier, attentiveness, BEDTIME + random.nextInt(1500), day, random::nextDouble);
                NoticeDirector.commit(ledger, NoticeMoment.BEDTIME, bedtime.level(), day, dayStart + BEDTIME);
                bedtimeSpoken += bedtime.level().isSpoken() ? 1 : 0;
                bedtimeGlance += bedtime.level() == NoticeLevel.GLANCE ? 1 : 0;
                spokenToday += bedtime.level().isSpoken() ? 1 : 0;

                busiestDay = Math.max(busiestDay, spokenToday);
            }
        }
        return new Tally(morningSpoken, morningGlance, returnSpoken, returnGlance,
                bedtimeSpoken, bedtimeGlance, busiestDay, backToBackMornings, DAYS * SEEDS.length);
    }

    private static void assertBetween(double low, double high, double actual, String what) {
        assertTrue(actual >= low && actual <= high, what + " was " + actual + " per 10 days, expected " + low + " to " + high);
    }

    @Test
    void reservedCompanionsAndAcquaintancesStaySilentThroughRoutineDays() {
        for (RelationshipTier tier : RelationshipTier.values()) {
            for (Attentiveness attentiveness : Attentiveness.values()) {
                boolean quiet = tier.compareTo(RelationshipTier.FRIEND) < 0 || attentiveness == Attentiveness.RESERVED;
                if (!quiet) {
                    continue;
                }
                Tally tally = simulate(tier, attentiveness);
                assertEquals(0, tally.morningSpoken() + tally.returnSpoken() + tally.bedtimeSpoken() + tally.morningGlance()
                                + tally.returnGlance() + tally.bedtimeGlance(),
                        tier + " " + attentiveness + " reacted to a routine day");
            }
        }
    }

    @Test
    void nobodyEverSpeaksOnTwoMorningsInARow() {
        for (RelationshipTier tier : RelationshipTier.values()) {
            for (Attentiveness attentiveness : Attentiveness.values()) {
                assertEquals(0, simulate(tier, attentiveness).backToBackMornings(),
                        tier + " " + attentiveness + " greeted two mornings running");
            }
        }
    }

    @Test
    void aBusyDayNeverExceedsTheDailyLineCap() {
        for (RelationshipTier tier : RelationshipTier.values()) {
            for (Attentiveness attentiveness : Attentiveness.values()) {
                int busiest = simulate(tier, attentiveness).busiestDay();
                assertTrue(busiest <= NoticePlanner.dailyLineCap(attentiveness),
                        tier + " " + attentiveness + " spoke " + busiest + " times in one day");
            }
        }
    }

    @Test
    void morningRatesStayInsideTheirDesignedBands() {
        Tally friendNormal = simulate(RelationshipTier.FRIEND, Attentiveness.NORMAL);
        assertBetween(0.4D, 1.6D, friendNormal.per10Days(friendNormal.morningSpoken()), "friend normal");
        Tally friendAttentive = simulate(RelationshipTier.FRIEND, Attentiveness.ATTENTIVE);
        assertBetween(1.0D, 3.0D, friendAttentive.per10Days(friendAttentive.morningSpoken()), "friend attentive");
        Tally closeNormal = simulate(RelationshipTier.CLOSE, Attentiveness.NORMAL);
        assertBetween(0.8D, 2.2D, closeNormal.per10Days(closeNormal.morningSpoken()), "close normal");
        Tally closeAttentive = simulate(RelationshipTier.CLOSE, Attentiveness.ATTENTIVE);
        assertBetween(2.0D, 4.5D, closeAttentive.per10Days(closeAttentive.morningSpoken()), "close attentive");
        Tally bondedNormal = simulate(RelationshipTier.BONDED, Attentiveness.NORMAL);
        assertBetween(1.2D, 2.8D, bondedNormal.per10Days(bondedNormal.morningSpoken()), "bonded normal");
        Tally bondedAttentive = simulate(RelationshipTier.BONDED, Attentiveness.ATTENTIVE);
        assertBetween(3.0D, 5.5D, bondedAttentive.per10Days(bondedAttentive.morningSpoken()), "bonded attentive");
    }

    @Test
    void bedtimeLinesAreRarerThanMorningLinesAtEveryBond() {
        for (RelationshipTier tier : new RelationshipTier[] {RelationshipTier.FRIEND, RelationshipTier.CLOSE, RelationshipTier.BONDED}) {
            for (Attentiveness attentiveness : new Attentiveness[] {Attentiveness.NORMAL, Attentiveness.ATTENTIVE}) {
                Tally tally = simulate(tier, attentiveness);
                assertTrue(tally.bedtimeSpoken() < tally.morningSpoken(),
                        tier + " " + attentiveness + " spoke at bedtime as often as in the morning");
            }
        }
    }

    @Test
    void routineReturnsAreMostlyAGestureAndRarelyWords() {
        for (RelationshipTier tier : new RelationshipTier[] {RelationshipTier.FRIEND, RelationshipTier.CLOSE, RelationshipTier.BONDED}) {
            for (Attentiveness attentiveness : new Attentiveness[] {Attentiveness.NORMAL, Attentiveness.ATTENTIVE}) {
                Tally tally = simulate(tier, attentiveness);
                double returnsPer10Days = TRIPS.length * 10.0D;
                assertTrue(tally.per10Days(tally.returnSpoken()) <= returnsPer10Days * 0.12D,
                        tier + " " + attentiveness + " spoke on more than one return in eight");
            }
        }
        Tally bondedAttentive = simulate(RelationshipTier.BONDED, Attentiveness.ATTENTIVE);
        assertTrue(bondedAttentive.returnGlance() > 0, "the most attentive companion never looked up when its owner came back");
    }

    @Test
    void speakingGrowsWithAttentivenessAndWithTheBond() {
        for (RelationshipTier tier : new RelationshipTier[] {RelationshipTier.FRIEND, RelationshipTier.CLOSE, RelationshipTier.BONDED}) {
            assertTrue(simulate(tier, Attentiveness.ATTENTIVE).morningSpoken() > simulate(tier, Attentiveness.NORMAL).morningSpoken(),
                    tier + " attentive did not speak more than normal");
        }
        for (Attentiveness attentiveness : new Attentiveness[] {Attentiveness.NORMAL, Attentiveness.ATTENTIVE}) {
            assertTrue(simulate(RelationshipTier.CLOSE, attentiveness).morningSpoken() > simulate(RelationshipTier.FRIEND, attentiveness).morningSpoken(),
                    attentiveness + " close did not speak more than friend");
            assertTrue(simulate(RelationshipTier.BONDED, attentiveness).morningSpoken() > simulate(RelationshipTier.CLOSE, attentiveness).morningSpoken(),
                    attentiveness + " bonded did not speak more than close");
        }
    }
}
