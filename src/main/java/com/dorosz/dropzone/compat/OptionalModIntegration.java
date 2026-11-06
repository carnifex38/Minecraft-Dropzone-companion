package com.dorosz.dropzone.compat;

import java.util.Map;

public interface OptionalModIntegration {

    void activate();

    String summary();

    default Map<String, Boolean> selfChecks() {
        return Map.of();
    }
}
