package com.dorosz.dropzone.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.state.CombatProgress;
import com.dorosz.dropzone.growth.state.GrowthLevels;

class CombatProgressTest {
    @Test
    void aFreshCompanionIsAtLevelZeroWithTheFirstLevelAhead() {
        CombatProgress progress = CombatProgress.of(0, 50);
        assertEquals(0, progress.level());
        assertEquals(0, progress.xpIntoLevel());
        assertEquals(7, progress.xpForNextLevel());
        assertEquals(0.0D, progress.fractionToNextLevel(), 0.0001D);
        assertFalse(progress.atMaxLevel());
    }

    @Test
    void exactlyOnALevelBoundaryTheLevelIsReachedAndTheBarIsEmpty() {
        CombatProgress progress = CombatProgress.of(GrowthLevels.totalXpForLevel(25), 50);
        assertEquals(25, progress.level());
        assertEquals(0, progress.xpIntoLevel());
        assertEquals(87, progress.xpForNextLevel());
    }

    @Test
    void insideALevelTheBarIsTheFractionDone() {
        CombatProgress progress = CombatProgress.of(GrowthLevels.totalXpForLevel(25) + 43, 50);
        assertEquals(25, progress.level());
        assertEquals(43, progress.xpIntoLevel());
        assertEquals(43.0D / 87.0D, progress.fractionToNextLevel(), 0.0001D);
    }

    @Test
    void atTheMaximumLevelTheBarIsFullAndNothingIsLeftToEarn() {
        CombatProgress progress = CombatProgress.of(GrowthLevels.maxXp(50), 50);
        assertEquals(50, progress.level());
        assertTrue(progress.atMaxLevel());
        assertEquals(0, progress.xpForNextLevel());
        assertEquals(1.0D, progress.fractionToNextLevel(), 0.0001D);
    }

    @Test
    void experienceBeyondTheCapAndBelowZeroIsClamped() {
        assertEquals(GrowthLevels.maxXp(50), CombatProgress.of(999_999, 50).totalXp());
        assertEquals(0, CombatProgress.of(-5, 50).totalXp());
    }

    @Test
    void aLowerConfiguredMaximumLevelCapsTheReadout() {
        CombatProgress progress = CombatProgress.of(GrowthLevels.maxXp(50), 10);
        assertEquals(10, progress.level());
        assertEquals(GrowthLevels.maxXp(10), progress.totalXp());
        assertTrue(progress.atMaxLevel());
    }
}
