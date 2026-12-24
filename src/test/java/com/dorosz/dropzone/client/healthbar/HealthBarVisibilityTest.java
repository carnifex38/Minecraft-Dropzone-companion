package com.dorosz.dropzone.client.healthbar;

import com.dorosz.dropzone.entity.StaminaStrip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HealthBarVisibilityTest {
    private static final float MAX = 20.0F;
    private static final long FRAME_MS = 16L;
    private static final float TOLERANCE = 0.0001F;

    private long nowMs = 1_000L;
    private final HealthBarVisibility state = new HealthBarVisibility();

    private void run(long durationMs, float health, boolean engaged, HealthBarDisplay mode) {
        this.run(durationMs, health, engaged, mode, false);
    }

    private void run(long durationMs, float health, boolean engaged, HealthBarDisplay mode, boolean suppressed) {
        long end = this.nowMs + durationMs;
        while (this.nowMs < end) {
            this.state.update(this.nowMs, health, MAX, engaged, mode, suppressed);
            this.nowMs += FRAME_MS;
        }
        this.state.update(this.nowMs, health, MAX, engaged, mode, suppressed);
    }

    @Test
    void aHealthyCompanionThatIsNotFightingShowsNoBar() {
        this.run(10_000L, MAX, false, HealthBarDisplay.WHEN_FIGHTING);

        assertEquals(0.0F, this.state.alpha());
    }

    @Test
    void theBarFadesInAsSoonAsTheCompanionHasATarget() {
        this.run(2_000L, MAX, false, HealthBarDisplay.WHEN_FIGHTING);
        this.run(HealthBarVisibility.FADE_IN_MS + FRAME_MS, MAX, true, HealthBarDisplay.WHEN_FIGHTING);

        assertEquals(1.0F, this.state.alpha());
    }

    @Test
    void theBarStaysForTheLingerAfterTheFightAndThenFadesOut() {
        this.run(500L, MAX, true, HealthBarDisplay.WHEN_FIGHTING);

        this.run(HealthBarVisibility.LINGER_MS - 600L, MAX, false, HealthBarDisplay.WHEN_FIGHTING);
        assertEquals(1.0F, this.state.alpha());

        this.run(1_000L + HealthBarVisibility.FADE_OUT_MS, MAX, false, HealthBarDisplay.WHEN_FIGHTING);
        assertEquals(0.0F, this.state.alpha());
    }

    @Test
    void takingDamageShowsTheBarEvenWithoutATarget() {
        this.run(1_000L, MAX, false, HealthBarDisplay.WHEN_FIGHTING);
        assertEquals(0.0F, this.state.alpha());

        this.run(HealthBarVisibility.FADE_IN_MS + FRAME_MS, 17.0F, false, HealthBarDisplay.WHEN_FIGHTING);
        assertEquals(1.0F, this.state.alpha());

        this.run(HealthBarVisibility.LINGER_MS + HealthBarVisibility.FADE_OUT_MS + 3 * FRAME_MS, 17.0F, false, HealthBarDisplay.WHEN_FIGHTING);
        assertEquals(0.0F, this.state.alpha());
    }

    @Test
    void aCompanionAtOrBelowHalfHealthKeepsItsBarWithNoFightAtAll() {
        this.run(60_000L, MAX * HealthBarVisibility.STAYS_AT_OR_BELOW_FRACTION, false, HealthBarDisplay.WHEN_FIGHTING);

        assertEquals(1.0F, this.state.alpha());
    }

    @Test
    void theBarGoesOnceHealthIsPastHalfAndNothingIsFighting() {
        this.run(10_000L, 6.0F, false, HealthBarDisplay.WHEN_FIGHTING);
        assertEquals(1.0F, this.state.alpha());

        this.run(HealthBarVisibility.FADE_OUT_MS + 3 * FRAME_MS, 11.0F, false, HealthBarDisplay.WHEN_FIGHTING);
        assertEquals(0.0F, this.state.alpha());
    }

    @Test
    void healingDoesNotStartTheLingerThatDamageDoes() {
        this.run(10_000L, 6.0F, false, HealthBarDisplay.WHEN_FIGHTING);
        this.run(200L, 8.0F, false, HealthBarDisplay.WHEN_FIGHTING);
        this.run(200L, 12.0F, false, HealthBarDisplay.WHEN_FIGHTING);
        this.run(HealthBarVisibility.FADE_OUT_MS, 12.0F, false, HealthBarDisplay.WHEN_FIGHTING);

        assertEquals(0.0F, this.state.alpha());
    }

    @Test
    void aFightKeepsTheBarOnEvenWhenHealthRisesPastHalf() {
        this.run(10_000L, 6.0F, true, HealthBarDisplay.WHEN_FIGHTING);
        this.run(3_000L, 15.0F, true, HealthBarDisplay.WHEN_FIGHTING);

        assertEquals(1.0F, this.state.alpha());
    }

    @Test
    void offNeverShowsABar() {
        this.run(5_000L, 2.0F, true, HealthBarDisplay.OFF);

        assertEquals(0.0F, this.state.alpha());
    }

    @Test
    void alwaysShowsABarForAHealthyCompanionAtRest() {
        this.run(2_000L, MAX, false, HealthBarDisplay.ALWAYS);

        assertEquals(1.0F, this.state.alpha());
    }

    @Test
    void aSuppressedOrDeadCompanionShowsNoBarInAnyMode() {
        this.run(2_000L, MAX, true, HealthBarDisplay.ALWAYS, true);
        assertEquals(0.0F, this.state.alpha());

        this.run(2_000L, 0.0F, true, HealthBarDisplay.ALWAYS);
        assertEquals(0.0F, this.state.alpha());
    }

    @Test
    void theRecentDamageSegmentHoldsThenDrainsToTheCurrentHealth() {
        this.run(1_000L, MAX, false, HealthBarDisplay.WHEN_FIGHTING);
        this.run(FRAME_MS, 10.0F, false, HealthBarDisplay.WHEN_FIGHTING);

        assertEquals(0.5F, this.state.fraction());
        assertEquals(1.0F, this.state.ghostFraction());

        this.run(HealthBarVisibility.GHOST_HOLD_MS - 4 * FRAME_MS, 10.0F, false, HealthBarDisplay.WHEN_FIGHTING);
        assertEquals(1.0F, this.state.ghostFraction());

        this.run(5_000L, 10.0F, false, HealthBarDisplay.WHEN_FIGHTING);
        assertEquals(0.5F, this.state.ghostFraction());
    }

    @Test
    void healingPullsTheRecentDamageSegmentUpWithTheBar() {
        this.run(1_000L, 10.0F, false, HealthBarDisplay.WHEN_FIGHTING);
        this.run(FRAME_MS, 5.0F, false, HealthBarDisplay.WHEN_FIGHTING);
        this.run(FRAME_MS, 16.0F, false, HealthBarDisplay.WHEN_FIGHTING);

        assertEquals(0.8F, this.state.fraction());
        assertEquals(0.8F, this.state.ghostFraction());
    }

    @Test
    void theFillColourIsGreenWhenHealthyAndRedWhenAlmostGone() {
        assertEquals(HealthBarPalette.GREEN, HealthBarPalette.fill(1.0F));
        assertEquals(HealthBarPalette.GREEN, HealthBarPalette.fill(HealthBarPalette.GREEN_FROM_FRACTION));
        assertEquals(HealthBarPalette.AMBER, HealthBarPalette.fill(HealthBarPalette.AMBER_AT_FRACTION));
        assertEquals(HealthBarPalette.RED, HealthBarPalette.fill(HealthBarPalette.RED_UP_TO_FRACTION));
        assertEquals(HealthBarPalette.RED, HealthBarPalette.fill(0.0F));

        int between = HealthBarPalette.fill(0.25F);
        assertEquals(0xFF, between >>> 24, "the fill is always opaque");
        assertTrue(((between >> 16) & 0xFF) >= ((HealthBarPalette.RED >> 16) & 0xFF), "the red channel never drops below the red end");
        assertTrue(((between >> 16) & 0xFF) <= ((HealthBarPalette.AMBER >> 16) & 0xFF), "the red channel never exceeds the amber end");
    }

    private void runStamina(long durationMs, int staminaPercent) {
        long end = this.nowMs + durationMs;
        while (this.nowMs < end) {
            this.state.updateStamina(this.nowMs, staminaPercent);
            this.nowMs += FRAME_MS;
        }
        this.state.updateStamina(this.nowMs, staminaPercent);
    }

    @Test
    void theStaminaStripFadesInWhileStaminaIsBelowFullAndShowsHowMuchIsLeft() {
        this.runStamina(HealthBarVisibility.FADE_IN_MS / 3, 60);
        assertTrue(this.state.staminaAlpha() > 0.0F && this.state.staminaAlpha() < 1.0F, "the strip is still fading in");
        this.runStamina(HealthBarVisibility.FADE_IN_MS, 60);
        assertEquals(1.0F, this.state.staminaAlpha());
        assertEquals(0.6F, this.state.staminaFraction(), TOLERANCE);
    }

    @Test
    void theStaminaStripFillsUpAndFadesOutOnceStaminaIsFull() {
        this.runStamina(HealthBarVisibility.FADE_IN_MS * 2, 40);
        this.runStamina(HealthBarVisibility.FADE_OUT_MS / 2, StaminaStrip.FULL_PERCENT);
        assertEquals(1.0F, this.state.staminaFraction(), TOLERANCE);
        assertTrue(this.state.staminaAlpha() > 0.0F && this.state.staminaAlpha() < 1.0F, "the full strip is still fading out");
        this.runStamina(HealthBarVisibility.FADE_OUT_MS, StaminaStrip.FULL_PERCENT);
        assertEquals(0.0F, this.state.staminaAlpha());
    }

    @Test
    void aCompanionWithNoStaminaReadingShowsNoStripAndALostReadingFadesOutAtItsLastLevel() {
        this.runStamina(1_000L, StaminaStrip.NO_STAMINA_PERCENT);
        assertEquals(0.0F, this.state.staminaAlpha());
        this.runStamina(HealthBarVisibility.FADE_IN_MS * 2, 30);
        this.runStamina(HealthBarVisibility.FADE_OUT_MS / 2, StaminaStrip.NO_STAMINA_PERCENT);
        assertEquals(0.3F, this.state.staminaFraction(), TOLERANCE);
        assertTrue(this.state.staminaAlpha() > 0.0F && this.state.staminaAlpha() < 1.0F, "the strip is still fading out");
        this.runStamina(HealthBarVisibility.FADE_OUT_MS, StaminaStrip.NO_STAMINA_PERCENT);
        assertEquals(0.0F, this.state.staminaAlpha());
    }

    @Test
    void theStaminaColourIsYellowWhenFullAndRedderTheMoreIsSpent() {
        assertEquals(HealthBarPalette.STAMINA_FULL, HealthBarPalette.stamina(1.0F));
        assertEquals(HealthBarPalette.STAMINA_FULL, HealthBarPalette.stamina(2.0F));
        assertEquals(HealthBarPalette.STAMINA_SPENT, HealthBarPalette.stamina(0.0F));
        assertEquals(HealthBarPalette.STAMINA_SPENT, HealthBarPalette.stamina(-1.0F));

        int half = HealthBarPalette.stamina(0.5F);
        assertEquals(0xFF, half >>> 24, "the fill is always opaque");
        assertTrue(((half >> 8) & 0xFF) > ((HealthBarPalette.STAMINA_SPENT >> 8) & 0xFF), "half-spent stamina is yellower than spent stamina");
        assertTrue(((half >> 8) & 0xFF) < ((HealthBarPalette.STAMINA_FULL >> 8) & 0xFF), "half-spent stamina is redder than full stamina");
    }

    @Test
    void theDisplayModeCyclesThroughAllThreeAndBack() {
        assertEquals(HealthBarDisplay.WHEN_FIGHTING, HealthBarDisplay.OFF.next());
        assertEquals(HealthBarDisplay.ALWAYS, HealthBarDisplay.WHEN_FIGHTING.next());
        assertEquals(HealthBarDisplay.OFF, HealthBarDisplay.ALWAYS.next());
        assertEquals("dropzone.health_bars.when_fighting", HealthBarDisplay.WHEN_FIGHTING.translationKey());
    }
}
