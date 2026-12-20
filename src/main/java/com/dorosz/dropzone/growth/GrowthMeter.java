package com.dorosz.dropzone.growth;

import java.util.Locale;
import java.util.Optional;

public enum GrowthMeter {
    COMBAT_LEVEL,
    BOND;

    public String jsonName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public static Optional<GrowthMeter> fromJsonName(String name) {
        for (GrowthMeter meter : values()) {
            if (meter.jsonName().equals(name)) {
                return Optional.of(meter);
            }
        }
        return Optional.empty();
    }
}
