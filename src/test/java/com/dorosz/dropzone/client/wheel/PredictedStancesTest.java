package com.dorosz.dropzone.client.wheel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.entity.CombatStance;

class PredictedStancesTest {
    private static final long NOW = 10_000L;

    @Test
    void withoutAPredictionTheServersStanceShows() {
        PredictedStances predicted = new PredictedStances();
        for (CombatStance stance : CombatStance.values()) {
            assertEquals(stance, predicted.effective(7, stance, NOW));
        }
    }

    @Test
    void aPredictedStanceShowsAtOnceWhileTheServerStillReportsTheOldOne() {
        PredictedStances predicted = new PredictedStances();
        predicted.predict(List.of(7, 8), CombatStance.AGGRESSIVE, NOW);

        assertEquals(CombatStance.AGGRESSIVE, predicted.effective(7, CombatStance.REACTIVE, NOW));
        assertEquals(CombatStance.AGGRESSIVE, predicted.effective(8, CombatStance.PASSIVE, NOW + 100L));
    }

    @Test
    void thePredictionOnlyCoversTheCompanionsItNamed() {
        PredictedStances predicted = new PredictedStances();
        predicted.predict(List.of(7), CombatStance.AGGRESSIVE, NOW);

        assertEquals(CombatStance.REACTIVE, predicted.effective(9, CombatStance.REACTIVE, NOW));
    }

    @Test
    void onceTheServerAgreesTheServerIsBelievedAgainEvenIfItChangesLater() {
        PredictedStances predicted = new PredictedStances();
        predicted.predict(List.of(7), CombatStance.AGGRESSIVE, NOW);

        assertEquals(CombatStance.AGGRESSIVE, predicted.effective(7, CombatStance.AGGRESSIVE, NOW + 80L));
        assertEquals(CombatStance.PASSIVE, predicted.effective(7, CombatStance.PASSIVE, NOW + 120L));
    }

    @Test
    void aPredictionTheServerNeverConfirmsExpires() {
        PredictedStances predicted = new PredictedStances();
        predicted.predict(List.of(7), CombatStance.AGGRESSIVE, NOW);

        assertEquals(CombatStance.AGGRESSIVE, predicted.effective(7, CombatStance.REACTIVE, NOW + PredictedStances.EXPIRES_AFTER_MILLIS - 1L));
        assertEquals(CombatStance.REACTIVE, predicted.effective(7, CombatStance.REACTIVE, NOW + PredictedStances.EXPIRES_AFTER_MILLIS));
        assertEquals(CombatStance.REACTIVE, predicted.effective(7, CombatStance.REACTIVE, NOW + 1L));
    }

    @Test
    void aSecondPredictionBeforeTheServerAnswersStepsOnFromTheFirst() {
        PredictedStances predicted = new PredictedStances();
        predicted.predict(List.of(7), CombatStance.DEFENSIVE, NOW);
        CombatStance shown = predicted.effective(7, CombatStance.PASSIVE, NOW + 30L);
        predicted.predict(List.of(7), shown.next(), NOW + 30L);

        assertEquals(CombatStance.REACTIVE, predicted.effective(7, CombatStance.PASSIVE, NOW + 40L));
        assertEquals(CombatStance.REACTIVE, predicted.effective(7, CombatStance.DEFENSIVE, NOW + 90L));
        assertEquals(CombatStance.REACTIVE, predicted.effective(7, CombatStance.REACTIVE, NOW + 140L));
    }
}
