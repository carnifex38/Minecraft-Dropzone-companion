package com.dorosz.dropzone.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.state.GrowthLevels;

class GrowthLevelsTest {
    @Test
    void totalsMatchTheVanillaExperienceCurve() {
        assertEquals(0, GrowthLevels.totalXpForLevel(0));
        assertEquals(7, GrowthLevels.totalXpForLevel(1));
        assertEquals(55, GrowthLevels.totalXpForLevel(5));
        assertEquals(160, GrowthLevels.totalXpForLevel(10));
        assertEquals(352, GrowthLevels.totalXpForLevel(16));
        assertEquals(394, GrowthLevels.totalXpForLevel(17));
        assertEquals(910, GrowthLevels.totalXpForLevel(25));
        assertEquals(1507, GrowthLevels.totalXpForLevel(31));
        assertEquals(1628, GrowthLevels.totalXpForLevel(32));
        assertEquals(5345, GrowthLevels.totalXpForLevel(50));
    }

    @Test
    void eachLevelCostsWhatVanillaChargesForTheNextLevel() {
        for (int level = 1; level <= GrowthLevelsTestSupport.LEVEL_LIMIT; level++) {
            int cost = GrowthLevels.totalXpForLevel(level) - GrowthLevels.totalXpForLevel(level - 1);
            assertEquals(GrowthLevelsTestSupport.vanillaCostToReach(level), cost, "cost to reach level " + level);
        }
    }

    @Test
    void negativeLevelsCostNothing() {
        assertEquals(0, GrowthLevels.totalXpForLevel(-3));
    }

    @Test
    void levelFollowsExperienceAndStopsAtTheCap() {
        assertEquals(0, GrowthLevels.levelForXp(0, 50));
        assertEquals(0, GrowthLevels.levelForXp(6, 50));
        assertEquals(1, GrowthLevels.levelForXp(7, 50));
        assertEquals(24, GrowthLevels.levelForXp(909, 50));
        assertEquals(25, GrowthLevels.levelForXp(910, 50));
        assertEquals(50, GrowthLevels.levelForXp(5345, 50));
        assertEquals(50, GrowthLevels.levelForXp(1_000_000, 50));
        assertEquals(10, GrowthLevels.levelForXp(1_000_000, 10));
    }

    @Test
    void progressWithinALevelAddsUpToTheNextLevelCost() {
        assertEquals(3, GrowthLevels.xpIntoLevel(10, 50));
        assertEquals(9, GrowthLevels.xpForNextLevel(10, 50));
        assertEquals(0, GrowthLevels.xpIntoLevel(5345, 50));
        assertEquals(0, GrowthLevels.xpForNextLevel(5345, 50));
        assertEquals(GrowthLevels.totalXpForLevel(50), GrowthLevels.maxXp(50));
    }

    private static final class GrowthLevelsTestSupport {
        static final int LEVEL_LIMIT = 100;

        static int vanillaCostToReach(int level) {
            int from = level - 1;
            if (from <= 15) {
                return 2 * from + 7;
            }
            if (from <= 30) {
                return 5 * from - 38;
            }
            return 9 * from - 158;
        }
    }
}
