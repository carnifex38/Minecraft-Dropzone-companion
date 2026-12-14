package com.dorosz.dropzone.client.healthbar;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

public final class HealthBarTracker {
    private static final Int2ObjectOpenHashMap<HealthBarVisibility> STATES = new Int2ObjectOpenHashMap<>();

    private HealthBarTracker() {}

    public static HealthBarVisibility stateFor(int entityId) {
        HealthBarVisibility state = STATES.get(entityId);
        if (state == null) {
            state = new HealthBarVisibility();
            STATES.put(entityId, state);
        }
        return state;
    }

    public static float nameTagLift(int entityId) {
        HealthBarVisibility state = STATES.get(entityId);
        return state == null ? 0.0F : state.nameTagLift();
    }

    public static void clearNameTagLifts() {
        if (STATES.isEmpty()) {
            return;
        }
        for (HealthBarVisibility state : STATES.values()) {
            state.clearNameTagLift();
        }
    }

    public static void remove(int entityId) {
        STATES.remove(entityId);
    }

    public static void clear() {
        STATES.clear();
    }
}
