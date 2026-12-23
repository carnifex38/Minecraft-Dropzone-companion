package com.dorosz.dropzone.compat.bettercombat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SwingTimingTest {

    private static final float TOLERANCE = 1.0E-4F;

    @Test
    void aSwingLastsOneAttackCooldown() {
        assertEquals(12.5F, SwingTiming.swingTicks(1.6D), TOLERANCE);
        assertEquals(5.0F, SwingTiming.swingTicks(4.0D), TOLERANCE);
    }

    @Test
    void aWeaponWithoutAnAttackSpeedSwingsOncePerSecond() {
        assertEquals(20.0F, SwingTiming.swingTicks(0.0D), TOLERANCE);
        assertEquals(20.0F, SwingTiming.swingTicks(-3.0D), TOLERANCE);
    }

    @Test
    void theWindUpIsItsShareOfTheSwingAtTheConfiguredPace() {
        assertEquals(3, SwingTiming.windUpTicks(12.5F, 0.5D, 0.5F));
        assertEquals(6, SwingTiming.windUpTicks(12.5F, 0.5D, 1.0F));
        assertEquals(10, SwingTiming.windUpTicks(20.0F, 0.5D, 1.0F));
    }

    @Test
    void aSwingAlwaysWindsUpForAtLeastOneTick() {
        assertEquals(1, SwingTiming.windUpTicks(12.5F, 0.0D, 0.5F));
        assertEquals(1, SwingTiming.windUpTicks(2.0F, 0.1D, 0.5F));
        assertEquals(1, SwingTiming.windUpTicks(12.5F, -1.0D, 0.5F));
    }

    @Test
    void aWindUpShareAboveOneCountsAsTheWholeSwing() {
        assertEquals(13, SwingTiming.windUpTicks(12.5F, 4.0D, 1.0F));
    }

    @Test
    void theComboIsRememberedForTheConfiguredNumberOfSwings() {
        assertEquals(38L, SwingTiming.comboMemoryTicks(12.5F, 3.0F));
        assertEquals(0L, SwingTiming.comboMemoryTicks(12.5F, -1.0F));
    }

    @Test
    void theComboWalksThroughTheAttacksAndStartsOver() {
        assertEquals(0, SwingTiming.comboStep(0, 3));
        assertEquals(1, SwingTiming.comboStep(1, 3));
        assertEquals(2, SwingTiming.comboStep(2, 3));
        assertEquals(0, SwingTiming.comboStep(3, 3));
        assertEquals(0, SwingTiming.comboStep(7, 1));
        assertEquals(0, SwingTiming.comboStep(5, 0));
    }

    @Test
    void theAnimationReachesItsImpactFrameWhenTheHitLands() {
        float windUpSpeed = SwingTiming.windUpPlaybackSpeed(20, 0.5D, 3, 12.5F);
        assertEquals(10.0F, windUpSpeed * 3, TOLERANCE);
    }

    @Test
    void theRestOfTheAnimationFillsTheRestOfTheSwing() {
        float followThroughSpeed = SwingTiming.followThroughPlaybackSpeed(20, 0.5D, 3, 12.5F);
        assertEquals(10.0F, followThroughSpeed * 9.5F, TOLERANCE);
    }

    @Test
    void anAnimationWithoutAWindUpPlaysAtOneSpeedAcrossTheSwing() {
        float windUpSpeed = SwingTiming.windUpPlaybackSpeed(20, 0.0D, 1, 11.0F);
        float followThroughSpeed = SwingTiming.followThroughPlaybackSpeed(20, 0.0D, 1, 11.0F);
        assertEquals(followThroughSpeed, windUpSpeed, TOLERANCE);
        assertEquals(2.0F, followThroughSpeed, TOLERANCE);
    }

    @Test
    void playbackSpeedsStayFiniteForDegenerateSwings() {
        assertEquals(1.0F, SwingTiming.followThroughPlaybackSpeed(20, 1.0D, 5, 5.0F), TOLERANCE);
        assertEquals(10.0F, SwingTiming.followThroughPlaybackSpeed(20, 0.5D, 9, 5.0F), TOLERANCE);
        assertEquals(0.5F, SwingTiming.windUpPlaybackSpeed(0, 0.5D, 0, 5.0F), TOLERANCE);
    }
}
