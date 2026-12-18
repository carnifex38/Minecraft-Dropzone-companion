package com.dorosz.dropzone.client.wheel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WheelFadeTest {
    private static final float TOLERANCE = 0.001F;

    @Test
    void aNewFadeIsHidden() {
        WheelFade fade = new WheelFade();
        assertEquals(0.0F, fade.opacity(5_000L), TOLERANCE);
        assertFalse(fade.isVisible(5_000L));
    }

    @Test
    void fadingInRisesLinearlyAndStopsAtFullOpacity() {
        WheelFade fade = new WheelFade();
        fade.fadeIn(1_000L);
        assertEquals(0.0F, fade.opacity(1_000L), TOLERANCE);
        assertEquals(0.5F, fade.opacity(1_000L + WheelFade.FADE_IN_MILLIS / 2), TOLERANCE);
        assertEquals(1.0F, fade.opacity(1_000L + WheelFade.FADE_IN_MILLIS), TOLERANCE);
        assertEquals(1.0F, fade.opacity(1_000L + WheelFade.FADE_IN_MILLIS * 10), TOLERANCE);
    }

    @Test
    void fadingOutFallsLinearlyAndStopsAtNothing() {
        WheelFade fade = new WheelFade();
        fade.fadeIn(0L);
        fade.fadeOut(1_000L);
        assertEquals(1.0F, fade.opacity(1_000L), TOLERANCE);
        assertEquals(0.5F, fade.opacity(1_000L + WheelFade.FADE_OUT_MILLIS / 2), TOLERANCE);
        assertEquals(0.0F, fade.opacity(1_000L + WheelFade.FADE_OUT_MILLIS), TOLERANCE);
        assertFalse(fade.isVisible(1_000L + WheelFade.FADE_OUT_MILLIS));
        assertEquals(0.0F, fade.opacity(1_000L + WheelFade.FADE_OUT_MILLIS * 10), TOLERANCE);
    }

    @Test
    void closingHalfwayThroughTheFadeInFadesOutFromWhereItWas() {
        WheelFade fade = new WheelFade();
        fade.fadeIn(0L);
        long closedAt = WheelFade.FADE_IN_MILLIS / 2;
        fade.fadeOut(closedAt);
        assertEquals(0.5F, fade.opacity(closedAt), TOLERANCE);
        assertEquals(0.0F, fade.opacity(closedAt + WheelFade.FADE_OUT_MILLIS / 2), TOLERANCE);
    }

    @Test
    void reopeningDuringTheFadeOutFadesBackInFromWhereItWas() {
        WheelFade fade = new WheelFade();
        fade.fadeIn(0L);
        fade.fadeOut(1_000L);
        long reopenedAt = 1_000L + WheelFade.FADE_OUT_MILLIS / 2;
        fade.fadeIn(reopenedAt);
        assertEquals(0.5F, fade.opacity(reopenedAt), TOLERANCE);
        assertEquals(1.0F, fade.opacity(reopenedAt + WheelFade.FADE_IN_MILLIS / 2), TOLERANCE);
    }

    @Test
    void hidingAtOnceSkipsTheFadeOut() {
        WheelFade fade = new WheelFade();
        fade.fadeIn(0L);
        fade.hideAtOnce();
        assertEquals(0.0F, fade.opacity(WheelFade.FADE_IN_MILLIS), TOLERANCE);
        assertFalse(fade.isVisible(WheelFade.FADE_IN_MILLIS));
    }

    @Test
    void anOpacityBelowTheTextAlphaFloorCountsAsHidden() {
        WheelFade fade = new WheelFade();
        fade.fadeIn(0L);
        long justBeforeVisible = (long) (WheelFade.FADE_IN_MILLIS * WheelFade.MIN_VISIBLE_OPACITY) - 1L;
        assertFalse(fade.isVisible(justBeforeVisible));
        assertTrue(fade.isVisible(WheelFade.FADE_IN_MILLIS / 2));
    }

    @Test
    void withOpacityScalesOnlyTheAlphaOfAColour() {
        assertEquals(0x803BA88A, WheelFade.withOpacity(0xFF3BA88A, 128.0F / 255.0F));
        assertEquals(0x553BA88A, WheelFade.withOpacity(0x553BA88A, 1.0F));
        assertEquals(0x003BA88A, WheelFade.withOpacity(0xFF3BA88A, 0.0F));
        assertEquals(0x2B000000, WheelFade.withOpacity(0x55000000, 0.5F));
    }

    @Test
    void textKeepsAnAlphaAboveTheLegacyOpaqueCutoffWhileVisible() {
        int alpha = WheelFade.withOpacity(0xFFFFFFFF, WheelFade.MIN_VISIBLE_OPACITY) >>> 24;
        assertTrue(alpha >= 4);
    }

    @Test
    void theWholeFadeIsQuick() {
        assertTrue(WheelFade.FADE_IN_MILLIS + WheelFade.FADE_OUT_MILLIS <= 400L);
    }

    @Test
    void holdingBeforeTheFadeOutKeepsFullOpacityForTheWholeHold() {
        WheelFade fade = new WheelFade();
        fade.fadeIn(0L);
        fade.fadeOutAfterHolding(1_000L, 500L);
        assertEquals(1.0F, fade.opacity(1_000L), TOLERANCE);
        assertEquals(1.0F, fade.opacity(1_499L), TOLERANCE);
        assertTrue(fade.isVisible(1_499L));
        assertEquals(0.5F, fade.opacity(1_500L + WheelFade.FADE_OUT_MILLIS / 2), TOLERANCE);
        assertEquals(0.0F, fade.opacity(1_500L + WheelFade.FADE_OUT_MILLIS), TOLERANCE);
        assertFalse(fade.isVisible(1_500L + WheelFade.FADE_OUT_MILLIS));
    }

    @Test
    void holdingFromAHalfOpenWheelShowsItFullyForTheHold() {
        WheelFade fade = new WheelFade();
        fade.fadeIn(0L);
        long releasedAt = WheelFade.FADE_IN_MILLIS / 2;
        assertEquals(0.5F, fade.opacity(releasedAt), TOLERANCE);
        fade.fadeOutAfterHolding(releasedAt, 500L);
        assertEquals(1.0F, fade.opacity(releasedAt), TOLERANCE);
        assertEquals(1.0F, fade.opacity(releasedAt + 499L), TOLERANCE);
    }

    @Test
    void anEmptyHoldIsAPlainFadeOut() {
        WheelFade fade = new WheelFade();
        fade.fadeIn(0L);
        fade.fadeOutAfterHolding(1_000L, 0L);
        assertEquals(0.5F, fade.opacity(1_000L + WheelFade.FADE_OUT_MILLIS / 2), TOLERANCE);
        assertEquals(0.0F, fade.opacity(1_000L + WheelFade.FADE_OUT_MILLIS), TOLERANCE);
    }

    @Test
    void reopeningDuringTheHoldKeepsTheWheelFullyVisible() {
        WheelFade fade = new WheelFade();
        fade.fadeIn(0L);
        fade.fadeOutAfterHolding(1_000L, 500L);
        fade.fadeIn(1_200L);
        assertEquals(1.0F, fade.opacity(1_200L), TOLERANCE);
        assertEquals(1.0F, fade.opacity(5_000L), TOLERANCE);
    }

    @Test
    void cancellingDuringTheHoldHidesTheWheelAtOnce() {
        WheelFade fade = new WheelFade();
        fade.fadeIn(0L);
        fade.fadeOutAfterHolding(1_000L, 500L);
        fade.hideAtOnce();
        assertEquals(0.0F, fade.opacity(1_200L), TOLERANCE);
        assertFalse(fade.isVisible(1_200L));
    }
}
