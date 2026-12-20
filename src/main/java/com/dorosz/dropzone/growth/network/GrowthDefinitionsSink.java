package com.dorosz.dropzone.growth.network;

import java.util.Optional;

public final class GrowthDefinitionsSink {
    private GrowthDefinitionsSink() {}

    private static volatile GrowthDefinitionsPayload latest;

    public static void handle(GrowthDefinitionsPayload payload) {
        latest = payload;
    }

    public static Optional<GrowthDefinitionsPayload> get() {
        return Optional.ofNullable(latest);
    }

    public static void clear() {
        latest = null;
    }
}
