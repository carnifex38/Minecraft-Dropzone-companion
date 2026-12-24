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
    void everyJobHasItsOwnSwitchName() {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (WorkJob job : WorkJob.values()) {
            keys.add(ServerRules.jobSwitchName(job));
        }
        assertEquals(WorkJob.values().length, keys.size());
        assertEquals("woodCutting", ServerRules.jobSwitchName(WorkJob.WOOD_CUTTING));
    }
}
