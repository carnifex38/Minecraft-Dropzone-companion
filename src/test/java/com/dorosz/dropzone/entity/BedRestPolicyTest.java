package com.dorosz.dropzone.entity;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BedRestPolicyTest {
    private static final int TICKS_PER_SECOND = 20;
    private static final int MINUTE_TICKS = 60 * TICKS_PER_SECOND;

    @Test
    void aCalmCompanionAtHomeByDayWithNothingToEatMayRecoverInBed() {
        assertTrue(BedRestPolicy.canRecoverInBed(BedRestPolicy.Situation.allClear()));
    }

    @Test
    void anyOneBlockerStopsBedRest() {
        BedRestPolicy.Situation clear = BedRestPolicy.Situation.allClear();
        List<BedRestPolicy.Situation> blocked = List.of(
                new BedRestPolicy.Situation(false, clear.outOfCombat(), clear.notWorking(), clear.ownerNotCalling(), clear.nothingToEat()),
                new BedRestPolicy.Situation(clear.homeInDaylight(), false, clear.notWorking(), clear.ownerNotCalling(), clear.nothingToEat()),
                new BedRestPolicy.Situation(clear.homeInDaylight(), clear.outOfCombat(), false, clear.ownerNotCalling(), clear.nothingToEat()),
                new BedRestPolicy.Situation(clear.homeInDaylight(), clear.outOfCombat(), clear.notWorking(), false, clear.nothingToEat()),
                new BedRestPolicy.Situation(clear.homeInDaylight(), clear.outOfCombat(), clear.notWorking(), clear.ownerNotCalling(), false)
        );
        for (int blocker = 0; blocker < blocked.size(); blocker++) {
            assertFalse(BedRestPolicy.canRecoverInBed(blocked.get(blocker)), "blocker number " + blocker + " must stop bed rest");
        }
    }

    @Test
    void aRestBeginsOnlyBelowHalfHealthAndOnceBegunContinuesUntilWhole() {
        assertFalse(BedRestPolicy.isRecovering(false, 20.0F, 20.0F), "a whole companion is not recovering");
        assertFalse(BedRestPolicy.isRecovering(false, 19.5F, 20.0F), "a scratch is not a wound to rest for");
        assertFalse(BedRestPolicy.isRecovering(false, 10.0F, 20.0F), "exactly half health is not less than half");
        assertTrue(BedRestPolicy.isRecovering(false, 9.5F, 20.0F), "under half health is a grievous wound");
        assertTrue(BedRestPolicy.isRecovering(true, 15.0F, 20.0F), "once recovering she stays so above the threshold");
        assertTrue(BedRestPolicy.isRecovering(true, 19.5F, 20.0F), "right up to the last half point");
        assertFalse(BedRestPolicy.isRecovering(true, 20.0F, 20.0F), "and full health ends it");
    }

    @Test
    void theThresholdIsAGrievousWoundOfAQuarterToAHalfOfHerHealth() {
        assertTrue(BedRestPolicy.RECOVERY_BEGINS_BELOW_HEALTH_FRACTION <= 0.5F, "the maintainer asked for under half health at the most");
        assertTrue(BedRestPolicy.RECOVERY_BEGINS_BELOW_HEALTH_FRACTION >= 0.25F, "and a quarter at the least");
    }

    @Test
    void theIdleDelayIsBetweenOneAndTwoMinutes() {
        assertTrue(BedRestPolicy.IDLE_TICKS_BEFORE_BED >= MINUTE_TICKS, "the maintainer asked for at least a minute of sitting idle");
        assertTrue(BedRestPolicy.IDLE_TICKS_BEFORE_BED <= 2 * MINUTE_TICKS, "the maintainer asked for at most two minutes of sitting idle");
    }

    @Test
    void calmTicksBuildUpOneReviewAtATimeAndStartOverWhenTheCalmIsBroken() {
        int calm = 0;
        int reviews = 0;
        while (!BedRestPolicy.isIdleLongEnough(calm)) {
            calm = BedRestPolicy.calmTicksAfterReview(calm, true);
            reviews++;
        }
        assertEquals(BedRestPolicy.IDLE_TICKS_BEFORE_BED, calm, "calm stops growing at the delay");
        assertEquals(BedRestPolicy.IDLE_TICKS_BEFORE_BED / BedRestPolicy.REVIEW_INTERVAL_TICKS, reviews, "one review every twenty ticks reaches the delay");
        assertEquals(BedRestPolicy.IDLE_TICKS_BEFORE_BED, BedRestPolicy.calmTicksAfterReview(calm, true), "waiting longer does not push the counter past the delay");
        assertEquals(0, BedRestPolicy.calmTicksAfterReview(calm, false), "a single review that is not calm throws the whole wait away");
        assertFalse(BedRestPolicy.isIdleLongEnough(BedRestPolicy.IDLE_TICKS_BEFORE_BED - 1), "one tick short is not long enough");
    }

    @Test
    void aKitchenThatCouldFeedHerPutsTheNextLookTwoHundredTicksAway() {
        int calm = BedRestPolicy.calmTicksWhenAKitchenCouldFeedHer();
        assertFalse(BedRestPolicy.isIdleLongEnough(calm));
        int reviewsUntilIdleAgain = 0;
        while (!BedRestPolicy.isIdleLongEnough(calm)) {
            calm = BedRestPolicy.calmTicksAfterReview(calm, true);
            reviewsUntilIdleAgain++;
        }
        assertEquals(BedRestPolicy.KITCHEN_RECHECK_TICKS, reviewsUntilIdleAgain * BedRestPolicy.REVIEW_INTERVAL_TICKS);
    }

    @Test
    void healingHappensOncePerIntervalAndOnlyWhileLyingAndWounded() {
        int progress = 0;
        int heals = 0;
        for (int tick = 1; tick <= 3 * BedRestPolicy.HEAL_INTERVAL_TICKS; tick++) {
            if (BedRestPolicy.completesAnInterval(progress)) {
                heals++;
                assertEquals(0, tick % BedRestPolicy.HEAL_INTERVAL_TICKS, "a heal lands exactly on every interval boundary");
            }
            progress = BedRestPolicy.regenProgressAfterATick(progress, true);
        }
        assertEquals(3, heals);

        progress = BedRestPolicy.HEAL_INTERVAL_TICKS - 2;
        assertEquals(0, BedRestPolicy.regenProgressAfterATick(progress, false), "getting up throws away the part-way progress");
    }

    @Test
    void aFullRecoveryTakesAFewMinutesNotSeconds() {
        int fromNearlyDead = BedRestPolicy.ticksToRecover(19.0F);
        assertTrue(fromNearlyDead >= 2 * MINUTE_TICKS, "from one point of health to twenty must take at least two minutes, took " + fromNearlyDead + " ticks");
        assertTrue(fromNearlyDead <= 5 * MINUTE_TICKS, "but not more than five minutes, took " + fromNearlyDead + " ticks");
        assertEquals(BedRestPolicy.HEAL_INTERVAL_TICKS, BedRestPolicy.ticksToRecover(1.0F), "one missing point takes one interval");
        assertEquals(0, BedRestPolicy.ticksToRecover(0.0F));
    }

    @Test
    void theHealIsHalfAHeartAtATime() {
        assertEquals(1.0F, BedRestPolicy.HEAL_PER_INTERVAL);
    }
}
