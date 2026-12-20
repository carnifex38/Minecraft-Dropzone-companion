package com.dorosz.dropzone.growth.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.social.RelationshipTier;

class GrowthTimersTest {
    private static final ActiveGrowth.StreakSpec MOMENTUM = new ActiveGrowth.StreakSpec(0.15D, 3, 120, 100);
    private static final ActiveGrowth.StackSpec VALOR = new ActiveGrowth.StackSpec(0.2D, 3, 100);
    private static final ActiveGrowth.SurviveSpec ENDURANCE = new ActiveGrowth.SurviveSpec(4.0D, 6000);

    private static GrowthTimers adaptedTo(String... picks) {
        ActiveGrowth active = ShippedGrowthData.compile(ShippedGrowthData.picks(picks), 25, RelationshipTier.BONDED);
        GrowthTimers timers = new GrowthTimers();
        timers.adaptTo(active);
        return timers;
    }

    @Test
    void threeLandedHitsInsideTheWindowStartTheStreak() {
        GrowthTimers timers = adaptedTo("combat/2/momentum");
        timers.recordLandedHit(MOMENTUM, 0L);
        timers.recordLandedHit(MOMENTUM, 40L);
        assertEquals(0.0D, timers.streakBonus(MOMENTUM, 41L), 1.0e-9D);
        timers.recordLandedHit(MOMENTUM, 80L);
        assertEquals(0.15D, timers.streakBonus(MOMENTUM, 81L), 1.0e-9D);
        assertEquals(0.15D, timers.streakBonus(MOMENTUM, 179L), 1.0e-9D);
        assertEquals(0.0D, timers.streakBonus(MOMENTUM, 180L), 1.0e-9D);
    }

    @Test
    void hitsSpreadOutsideTheWindowNeverStartTheStreak() {
        GrowthTimers timers = adaptedTo("combat/2/momentum");
        timers.recordLandedHit(MOMENTUM, 0L);
        timers.recordLandedHit(MOMENTUM, 70L);
        timers.recordLandedHit(MOMENTUM, 140L);
        assertEquals(0.0D, timers.streakBonus(MOMENTUM, 141L), 1.0e-9D);
        timers.recordLandedHit(MOMENTUM, 150L);
        assertEquals(0.15D, timers.streakBonus(MOMENTUM, 151L), 1.0e-9D);
    }

    @Test
    void killStacksBuildToTheMaximumAndLapseTogether() {
        GrowthTimers timers = new GrowthTimers();
        timers.recordKill(VALOR, 0L);
        assertEquals(0.2D, timers.stackBonus(VALOR, 1L), 1.0e-9D);
        timers.recordKill(VALOR, 10L);
        timers.recordKill(VALOR, 20L);
        timers.recordKill(VALOR, 30L);
        assertEquals(0.6D, timers.stackBonus(VALOR, 31L), 1.0e-9D);
        assertEquals(3, timers.activeStacks(31L));
        assertEquals(0.6D, timers.stackBonus(VALOR, 129L), 1.0e-9D);
        assertEquals(0.0D, timers.stackBonus(VALOR, 130L), 1.0e-9D);
        timers.recordKill(VALOR, 500L);
        assertEquals(0.2D, timers.stackBonus(VALOR, 501L), 1.0e-9D);
    }

    @Test
    void enduranceFiresOnceThenCoolsDown() {
        GrowthTimers timers = new GrowthTimers();
        assertTrue(timers.isSurviveReady(0L));
        timers.recordSurvived(ENDURANCE, 100L);
        assertFalse(timers.isSurviveReady(101L));
        assertFalse(timers.isSurviveReady(6099L));
        assertTrue(timers.isSurviveReady(6100L));
    }

    @Test
    void aWindowStaysShutUntilItsCooldownEnds() {
        ActiveGrowth rally = ShippedGrowthData.compile(ShippedGrowthData.picks("heart/2/rally"), 1, RelationshipTier.BONDED);
        GrowthTimers timers = new GrowthTimers();
        timers.adaptTo(rally);
        ActiveGrowth.WindowSpec spec = rally.windows()[0];
        assertTrue(timers.isWindowReady(0, 0L));
        timers.openWindow(0, spec, 0L);
        assertTrue(timers.isWindowOpen(0, 100L));
        assertFalse(timers.isWindowOpen(0, 160L));
        assertFalse(timers.isWindowReady(0, 160L));
        assertFalse(timers.isWindowReady(0, 1359L));
        assertTrue(timers.isWindowReady(0, 1360L));
    }

    @Test
    void firstHitMemoryHoldsTheLastSixteenTargets() {
        GrowthTimers timers = new GrowthTimers();
        assertFalse(timers.hasHit(7));
        timers.rememberHit(7);
        assertTrue(timers.hasHit(7));
        for (int target = 100; target < 116; target++) {
            timers.rememberHit(target);
        }
        assertFalse(timers.hasHit(7));
        assertTrue(timers.hasHit(115));
    }

    @Test
    void regenHealsOncePerIntervalAndCarriesTheRemainder() {
        ActiveGrowth.RegenSpec comfort = new ActiveGrowth.RegenSpec(2.0D, 400, EffectConditions.NONE);
        GrowthTimers timers = new GrowthTimers();
        double healed = 0.0D;
        for (int second = 0; second < 19; second++) {
            healed += timers.advanceRegen(comfort, 20);
        }
        assertEquals(0.0D, healed, 1.0e-9D);
        assertEquals(2.0D, timers.advanceRegen(comfort, 20), 1.0e-9D);
        assertEquals(0.0D, timers.advanceRegen(comfort, 20), 1.0e-9D);
    }

    @Test
    void adaptingKeepsTheCooldownsOfAPickThatDidNotChange() {
        ActiveGrowth rally = ShippedGrowthData.compile(ShippedGrowthData.picks("heart/2/rally"), 1, RelationshipTier.BONDED);
        GrowthTimers timers = new GrowthTimers();
        timers.adaptTo(rally);
        timers.openWindow(0, rally.windows()[0], 0L);
        timers.recordSurvived(ENDURANCE, 0L);
        timers.adaptTo(ShippedGrowthData.compile(ShippedGrowthData.picks("heart/2/rally", "combat/0/fierce"), 5, RelationshipTier.BONDED));
        assertTrue(timers.isWindowOpen(0, 100L));
        assertFalse(timers.isSurviveReady(100L));
    }
}
