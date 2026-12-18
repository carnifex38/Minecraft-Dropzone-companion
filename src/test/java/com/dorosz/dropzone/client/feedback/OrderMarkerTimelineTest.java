package com.dorosz.dropzone.client.feedback;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.homebase.PartyFeedbackKind;

class OrderMarkerTimelineTest {
    private static final float TOLERANCE = 0.001F;
    private static final int LIFETIME = OrderMarkerTimeline.MOVE_LIFETIME_TICKS;

    @Test
    void everyDrawnKindLivesLongerThanItsFadeInAndFadeOut() {
        for (PartyFeedbackKind kind : PartyFeedbackKind.values()) {
            if (kind != PartyFeedbackKind.RELEASE) {
                assertTrue(
                        OrderMarkerTimeline.lifetimeTicks(kind) > OrderMarkerTimeline.RISE_TICKS + OrderMarkerTimeline.FALL_TICKS,
                        kind + " would never reach full intensity");
            }
        }
    }

    @Test
    void aReleaseHasNoLifetimeAndIsAlreadyExpired() {
        assertEquals(0, OrderMarkerTimeline.lifetimeTicks(PartyFeedbackKind.RELEASE));
        assertTrue(OrderMarkerTimeline.hasExpired(PartyFeedbackKind.RELEASE, 0L));
    }

    @Test
    void theVeinOutlineOutlastsTheBeamAndTheTargetOutline() {
        assertTrue(OrderMarkerTimeline.MINE_LIFETIME_TICKS > OrderMarkerTimeline.MOVE_LIFETIME_TICKS);
        assertTrue(OrderMarkerTimeline.MOVE_LIFETIME_TICKS > OrderMarkerTimeline.ATTACK_LIFETIME_TICKS);
    }

    @Test
    void aMarkerCountsAsVisibleOnlyWhileItIsAboveTheVisibilityFloor() {
        PartyFeedbackKind kind = PartyFeedbackKind.ATTACK;
        int lifetime = OrderMarkerTimeline.lifetimeTicks(kind);
        assertFalse(OrderMarkerTimeline.isVisible(kind, -2.0F));
        assertFalse(OrderMarkerTimeline.isVisible(kind, 0.0F));
        assertTrue(OrderMarkerTimeline.isVisible(kind, OrderMarkerTimeline.RISE_TICKS));
        assertTrue(OrderMarkerTimeline.isVisible(kind, lifetime / 2.0F));
        assertTrue(OrderMarkerTimeline.isVisible(kind, lifetime - 10.0F));
        assertFalse(OrderMarkerTimeline.isVisible(kind, lifetime - 0.01F));
        assertFalse(OrderMarkerTimeline.isVisible(kind, lifetime));
        assertFalse(OrderMarkerTimeline.isVisible(kind, lifetime + 5.0F));
    }

    @Test
    void aReleaseIsNeverVisible() {
        for (float age = -5.0F; age < 200.0F; age += 0.5F) {
            assertFalse(OrderMarkerTimeline.isVisible(PartyFeedbackKind.RELEASE, age));
        }
    }

    @Test
    void aMarkerIsInvisibleBeforeItStartsAndAfterItEnds() {
        assertEquals(0.0F, OrderMarkerTimeline.intensity(-3.0F, LIFETIME), TOLERANCE);
        assertEquals(0.0F, OrderMarkerTimeline.intensity(0.0F, LIFETIME), TOLERANCE);
        assertEquals(0.0F, OrderMarkerTimeline.intensity(LIFETIME, LIFETIME), TOLERANCE);
        assertEquals(0.0F, OrderMarkerTimeline.intensity(LIFETIME + 40.0F, LIFETIME), TOLERANCE);
    }

    @Test
    void aMarkerHoldsFullIntensityBetweenTheRiseAndTheFall() {
        assertEquals(1.0F, OrderMarkerTimeline.intensity(OrderMarkerTimeline.RISE_TICKS, LIFETIME), TOLERANCE);
        assertEquals(1.0F, OrderMarkerTimeline.intensity(LIFETIME / 2.0F, LIFETIME), TOLERANCE);
        assertEquals(1.0F, OrderMarkerTimeline.intensity(LIFETIME - OrderMarkerTimeline.FALL_TICKS, LIFETIME), TOLERANCE);
    }

    @Test
    void theRiseGrowsWithoutDippingAndSoDoesTheFallShrink() {
        float previous = 0.0F;
        for (float age = 0.0F; age <= OrderMarkerTimeline.RISE_TICKS; age += 0.25F) {
            float intensity = OrderMarkerTimeline.intensity(age, LIFETIME);
            assertTrue(intensity >= previous - TOLERANCE, "intensity dipped at age " + age);
            previous = intensity;
        }
        previous = 1.0F;
        for (float age = LIFETIME - OrderMarkerTimeline.FALL_TICKS; age <= LIFETIME; age += 0.25F) {
            float intensity = OrderMarkerTimeline.intensity(age, LIFETIME);
            assertTrue(intensity <= previous + TOLERANCE, "intensity rose again at age " + age);
            previous = intensity;
        }
    }

    @Test
    void intensityNeverLeavesZeroToOne() {
        for (float age = -10.0F; age <= LIFETIME + 10.0F; age += 0.5F) {
            float intensity = OrderMarkerTimeline.intensity(age, LIFETIME);
            assertTrue(intensity >= 0.0F && intensity <= 1.0F, "intensity " + intensity + " at age " + age);
        }
    }

    @Test
    void theRiseIsHalfwayUpAtHalfTheRiseTime() {
        assertEquals(0.5F, OrderMarkerTimeline.intensity(OrderMarkerTimeline.RISE_TICKS / 2.0F, LIFETIME), TOLERANCE);
    }

    @Test
    void theFallIsHalfwayDownAtHalfTheFallTime() {
        assertEquals(0.5F, OrderMarkerTimeline.intensity(LIFETIME - OrderMarkerTimeline.FALL_TICKS / 2.0F, LIFETIME), TOLERANCE);
    }

    @Test
    void aMarkerExpiresExactlyWhenItsLifetimeIsUp() {
        assertFalse(OrderMarkerTimeline.hasExpired(PartyFeedbackKind.MOVE, OrderMarkerTimeline.MOVE_LIFETIME_TICKS - 1L));
        assertTrue(OrderMarkerTimeline.hasExpired(PartyFeedbackKind.MOVE, OrderMarkerTimeline.MOVE_LIFETIME_TICKS));
        assertTrue(OrderMarkerTimeline.hasExpired(PartyFeedbackKind.ATTACK, OrderMarkerTimeline.ATTACK_LIFETIME_TICKS));
        assertFalse(OrderMarkerTimeline.hasExpired(PartyFeedbackKind.MINE, OrderMarkerTimeline.ATTACK_LIFETIME_TICKS));
    }

    @Test
    void aMarkerFromTheFutureIsTreatedAsExpired() {
        assertTrue(OrderMarkerTimeline.hasExpired(PartyFeedbackKind.MOVE, -1L));
    }

    @Test
    void thePulseStaysBetweenItsFloorAndFullAndReachesBoth() {
        float lowest = Float.MAX_VALUE;
        float highest = -Float.MAX_VALUE;
        for (float age = 0.0F; age <= OrderMarkerTimeline.PULSE_PERIOD_TICKS * 3; age += 0.1F) {
            float pulse = OrderMarkerTimeline.pulse(age);
            assertTrue(pulse >= OrderMarkerTimeline.PULSE_FLOOR - TOLERANCE && pulse <= 1.0F + TOLERANCE, "pulse " + pulse);
            lowest = Math.min(lowest, pulse);
            highest = Math.max(highest, pulse);
        }
        assertEquals(OrderMarkerTimeline.PULSE_FLOOR, lowest, 0.01F);
        assertEquals(1.0F, highest, 0.01F);
    }

    @Test
    void thePulseRepeatsEveryPeriod() {
        float age = 3.7F;
        assertEquals(OrderMarkerTimeline.pulse(age), OrderMarkerTimeline.pulse(age + OrderMarkerTimeline.PULSE_PERIOD_TICKS), TOLERANCE);
    }
}
