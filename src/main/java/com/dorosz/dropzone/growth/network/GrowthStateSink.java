package com.dorosz.dropzone.growth.network;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class GrowthStateSink {
    private static final Map<Integer, GrowthStatePayload> LATEST = new ConcurrentHashMap<>();

    private GrowthStateSink() {}

    public static void handle(GrowthStatePayload payload) {
        LATEST.merge(payload.entityId(), payload, (current, incoming) -> current.equals(incoming) ? current : incoming);
    }

    public static Optional<GrowthStatePayload> get(int entityId) {
        return Optional.ofNullable(LATEST.get(entityId));
    }

    public static void forget(int entityId) {
        LATEST.remove(entityId);
    }

    public static void clear() {
        LATEST.clear();
    }
}
