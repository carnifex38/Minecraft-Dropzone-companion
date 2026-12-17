package com.dorosz.dropzone.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkJobSettingsTest {
    private static final WorkJobSettings FRESH = WorkJobSettings.decode("0;2,2;");

    @Test
    void aFreshJobReportsItsDefaultTogglesBeforeAnyHasBeenStored() {
        assertTrue(FRESH.isTaskToggleOn(WorkJob.MINING, 0));
        assertFalse(FRESH.isTaskToggleOn(WorkJob.MINING, 1));
        assertFalse(FRESH.isTaskToggleOn(WorkJob.FISHING, 0));
        assertFalse(FRESH.isTaskToggleOn(WorkJob.WOOD_CUTTING, 0));
        assertTrue(FRESH.isTaskToggleOn(WorkJob.COURIER, 0));
        assertTrue(FRESH.isTaskToggleOn(WorkJob.HUSBANDRY, 4));
    }

    @Test
    void storedTogglesWinOverTheDefaults() {
        WorkJobSettings stored = WorkJobSettings.decode("0;2,2;false,false");
        assertFalse(stored.isTaskToggleOn(WorkJob.MINING, 0));
        assertFalse(stored.isTaskToggleOn(WorkJob.MINING, 1));
    }

    @Test
    void aToggleChangeOnAFreshJobIsStoredAndKeepsTheOtherDefaults() {
        WorkJobSettings updated = FRESH.withTaskToggle(WorkJob.MINING, 1, false);
        assertArrayEquals(new boolean[] {true, false}, updated.taskToggles());
        assertEquals(FRESH.fieldIndex(), updated.fieldIndex());
        assertArrayEquals(FRESH.sliderIndices(), updated.sliderIndices());
    }

    @Test
    void turningOnAToggleThatDefaultsOffStoresIt() {
        assertArrayEquals(new boolean[] {true}, FRESH.withTaskToggle(WorkJob.WOOD_CUTTING, 0, true).taskToggles());
    }

    @Test
    void aJobStoredWithFewerTogglesThanItNowHasIsPaddedWithDefaults() {
        WorkJobSettings storedBeforeTheFifthToggleExisted = WorkJobSettings.decode("0;2,2,2;true,true,true,true");
        WorkJobSettings updated = storedBeforeTheFifthToggleExisted.withTaskToggle(WorkJob.HUSBANDRY, 4, false);
        assertArrayEquals(new boolean[] {true, true, true, true, false}, updated.taskToggles());
    }

    @Test
    void turningOnFishWhileFollowingStoresIt() {
        assertArrayEquals(new boolean[] {true}, FRESH.withTaskToggle(WorkJob.FISHING, 0, true).taskToggles());
    }

    @Test
    void anIndexOutsideTheJobsToggleCountChangesNothing() {
        assertSame(FRESH, FRESH.withTaskToggle(WorkJob.MINING, 2, true));
        assertSame(FRESH, FRESH.withTaskToggle(WorkJob.MINING, -1, true));
        assertSame(FRESH, FRESH.withTaskToggle(WorkJob.CRAFTING, 0, true));
    }

    @Test
    void aChangedToggleSurvivesTheEncodingRoundTrip() {
        WorkJobSettings decoded = WorkJobSettings.decode(FRESH.withTaskToggle(WorkJob.MINING, 1, false).encode());
        assertTrue(decoded.isTaskToggleOn(WorkJob.MINING, 0));
        assertFalse(decoded.isTaskToggleOn(WorkJob.MINING, 1));
    }

    @Test
    void everyJobOnlyDefaultsTogglesItActuallyHas() {
        for (WorkJob job : WorkJob.values()) {
            assertFalse(job.defaultTaskToggle(job.taskToggleCount()), job + " must not default a toggle past its count");
            assertFalse(job.defaultTaskToggle(-1), job + " must not default a negative toggle");
        }
    }
}
