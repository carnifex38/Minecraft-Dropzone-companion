package com.dorosz.dropzone.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdventureSettingsMigrationTest {
    private static final int MINE_WHILE_FOLLOWING = 1;
    private static final int FISH_WHILE_FOLLOWING = 0;

    @Test
    void aMinerWhoseJobWasOnAndNeverTouchedTheToggleKeepsMiningWhileFollowing() {
        WorkJobSettings legacy = WorkJobSettings.decode("0;2,2;");
        assertTrue(AdventureSettingsMigration.forMining(true, legacy).isTaskToggleOn(WorkJob.MINING, MINE_WHILE_FOLLOWING));
    }

    @Test
    void aMinerWhoseJobWasOffDoesNotStartMiningWhileFollowing() {
        WorkJobSettings legacy = WorkJobSettings.decode("0;2,2;");
        assertFalse(AdventureSettingsMigration.forMining(false, legacy).isTaskToggleOn(WorkJob.MINING, MINE_WHILE_FOLLOWING));
    }

    @Test
    void aStoredOffToggleStaysOffEvenWithTheJobOn() {
        WorkJobSettings legacy = WorkJobSettings.decode("0;2,2;true,false");
        assertFalse(AdventureSettingsMigration.forMining(true, legacy).isTaskToggleOn(WorkJob.MINING, MINE_WHILE_FOLLOWING));
    }

    @Test
    void aStoredOnToggleIsSwitchedOffWhenTheJobWasOff() {
        WorkJobSettings legacy = WorkJobSettings.decode("0;2,2;true,true");
        assertFalse(AdventureSettingsMigration.forMining(false, legacy).isTaskToggleOn(WorkJob.MINING, MINE_WHILE_FOLLOWING));
    }

    @Test
    void theFreeRoamToggleAndTheSlidersAreLeftAlone() {
        WorkJobSettings legacy = WorkJobSettings.decode("0;3,1;false,true");
        WorkJobSettings migrated = AdventureSettingsMigration.forMining(true, legacy);
        assertArrayEquals(new boolean[] {false, true}, migrated.taskToggles());
        assertArrayEquals(new int[] {3, 1}, migrated.sliderIndices());
        assertEquals(0, migrated.fieldIndex());
    }

    @Test
    void aFreeRoamToggleThatWasNeverStoredKeepsItsDefaultOn() {
        WorkJobSettings migrated = AdventureSettingsMigration.forMining(false, WorkJobSettings.decode("0;2,2;"));
        assertTrue(migrated.isTaskToggleOn(WorkJob.MINING, 0));
    }

    @Test
    void anAutoFisherWhoseJobWasOnKeepsFishingWhileFollowing() {
        WorkJobSettings legacy = WorkJobSettings.decode("0;2;");
        assertTrue(AdventureSettingsMigration.forFishing(true, legacy).isTaskToggleOn(WorkJob.FISHING, FISH_WHILE_FOLLOWING));
    }

    @Test
    void aManualFisherOrAFisherWhoseJobWasOffDoesNotStartFishingWhileFollowing() {
        WorkJobSettings auto = WorkJobSettings.decode("0;2;");
        WorkJobSettings manual = WorkJobSettings.decode("1;2;");
        assertFalse(AdventureSettingsMigration.forFishing(false, auto).isTaskToggleOn(WorkJob.FISHING, FISH_WHILE_FOLLOWING));
        assertFalse(AdventureSettingsMigration.forFishing(true, manual).isTaskToggleOn(WorkJob.FISHING, FISH_WHILE_FOLLOWING));
        assertFalse(AdventureSettingsMigration.forFishing(false, manual).isTaskToggleOn(WorkJob.FISHING, FISH_WHILE_FOLLOWING));
    }

    @Test
    void theFishingSliderAndFieldSurviveTheMigration() {
        WorkJobSettings migrated = AdventureSettingsMigration.forFishing(true, WorkJobSettings.decode("0;4;"));
        assertArrayEquals(new int[] {4}, migrated.sliderIndices());
        assertEquals(0, migrated.fieldIndex());
    }
}
