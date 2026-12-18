package com.dorosz.dropzone.client.wheel;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import com.dorosz.dropzone.entity.CombatStance;

public final class PredictedStances {
    public static final long EXPIRES_AFTER_MILLIS = 2000L;

    private final Map<Integer, Prediction> pending = new HashMap<>();

    public void predict(Collection<Integer> entityIds, CombatStance stance, long nowMillis) {
        for (int entityId : entityIds) {
            this.pending.put(entityId, new Prediction(stance, nowMillis + EXPIRES_AFTER_MILLIS));
        }
    }

    public CombatStance effective(int entityId, CombatStance actual, long nowMillis) {
        Prediction prediction = this.pending.get(entityId);
        if (prediction == null) {
            return actual;
        }
        if (prediction.stance() == actual || nowMillis >= prediction.expiresAtMillis()) {
            this.pending.remove(entityId);
            return actual;
        }
        return prediction.stance();
    }

    private record Prediction(CombatStance stance, long expiresAtMillis) {}
}
