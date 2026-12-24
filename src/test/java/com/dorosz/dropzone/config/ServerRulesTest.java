package com.dorosz.dropzone.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dorosz.dropzone.entity.WorkJob;

import org.junit.jupiter.api.Test;

class ServerRulesTest {
    @Test
    void theFollowerLimitStaysBetweenOneAndTheThreePlacesOfTheWheel() {
        assertEquals(3, ServerRules.followerLimit(3));
        assertEquals(2, ServerRules.followerLimit(2));
        assertEquals(3, ServerRules.followerLimit(9));
        assertEquals(1, ServerRules.followerLimit(0));
    }

    @Test
    void zeroMeansNoCompanionLimitAndALimitStopsOnlyTheNextClaim() {
        assertTrue(ServerRules.mayClaimAnother(500, ServerRules.NO_COMPANION_LIMIT));
        assertTrue(ServerRules.mayClaimAnother(1, 2));
        assertFalse(ServerRules.mayClaimAnother(2, 2));
        assertFalse(ServerRules.mayClaimAnother(5, 2));
    }

    @Test
    void rareIsTheSpreadTheWorldsWereBuiltWithAndEveryStepIsDenserThanTheLast() {
        assertEquals(34, HouseFrequency.RARE.spacingInChunks());
        assertEquals(26, HouseFrequency.RARE.separationInChunks());
        assertEquals(HouseFrequency.RARE, HouseFrequency.DEFAULT);
        assertFalse(HouseFrequency.OFF.generates());
        HouseFrequency[] steps = {HouseFrequency.RARE, HouseFrequency.UNCOMMON, HouseFrequency.COMMON};
        for (int index = 0; index < steps.length; index++) {
            assertTrue(steps[index].generates());
            assertTrue(steps[index].separationInChunks() < steps[index].spacingInChunks(), steps[index] + " leaves room to place");
            if (index > 0) {
                assertTrue(steps[index].spacingInChunks() < steps[index - 1].spacingInChunks(), steps[index] + " is denser");
            }
        }
        assertTrue(HouseFrequency.OFF.separationInChunks() < HouseFrequency.OFF.spacingInChunks());
    }

    @Test
    void theDefaultSummonWaitsAreTheOneAndTwoMinutesTheGameShippedWith() {
        assertEquals(1200, ServerRules.ticksOf(ServerRules.SUMMON_WAIT_WITH_HOME_SECONDS));
        assertEquals(2400, ServerRules.ticksOf(ServerRules.SUMMON_WAIT_WITHOUT_HOME_SECONDS));
        assertEquals(0, ServerRules.ticksOf(0));
        assertEquals(0, ServerRules.ticksOf(-5));
    }

    @Test
    void damageIsMultipliedAndNeverGoesBelowNothing() {
        assertEquals(6.0F, ServerRules.scaledDamage(6.0F, 1.0));
        assertEquals(3.0F, ServerRules.scaledDamage(6.0F, 0.5));
        assertEquals(12.0F, ServerRules.scaledDamage(6.0F, 2.0));
        assertEquals(0.0F, ServerRules.scaledDamage(6.0F, 0.0));
        assertEquals(0.0F, ServerRules.scaledDamage(6.0F, -1.0));
    }

    @Test
    void experienceIsScaledAndASmallGainStillCountsUnlessTheRateIsNothing() {
        assertEquals(7, ServerRules.scaledExperience(7, 1.0));
        assertEquals(14, ServerRules.scaledExperience(7, 2.0));
        assertEquals(1, ServerRules.scaledExperience(1, 0.1));
        assertEquals(0, ServerRules.scaledExperience(7, 0.0));
        assertEquals(0, ServerRules.scaledExperience(0, 2.0));
    }

    @Test
    void aRadiusIsHeldBetweenTheSmallestAndWhatTheServerAllows() {
        assertEquals(128, ServerRules.radiusWithin(128, 16, 128));
        assertEquals(48, ServerRules.radiusWithin(128, 16, 48));
        assertEquals(32, ServerRules.radiusWithin(32, 16, 48));
        assertEquals(16, ServerRules.radiusWithin(4, 16, 48));
        assertEquals(16, ServerRules.radiusWithin(40, 16, 8));
    }

    @Test
    void boutsOfTheirOwnComeAboutOncePerTheDaysSetAndNeverAtZero() {
        assertEquals(4800, ServerRules.oneChanceInThisManyChecksOfABoutOfTheirOwn(ServerRules.DAYS_BETWEEN_BOUTS_OF_THEIR_OWN, 10));
        assertEquals(2400, ServerRules.oneChanceInThisManyChecksOfABoutOfTheirOwn(1, 10));
        assertTrue(ServerRules.sparOnTheirOwn(1));
        assertFalse(ServerRules.sparOnTheirOwn(ServerRules.NO_BOUTS_OF_THEIR_OWN));
    }

    @Test
    void everyJobHasItsOwnSwitchName() {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (WorkJob job : WorkJob.values()) {
            keys.add(ServerRules.jobSwitchName(job));
        }
        assertEquals(WorkJob.values().length, keys.size());
        assertEquals("woodCutting", ServerRules.jobSwitchName(WorkJob.WOOD_CUTTING));
    }
}
