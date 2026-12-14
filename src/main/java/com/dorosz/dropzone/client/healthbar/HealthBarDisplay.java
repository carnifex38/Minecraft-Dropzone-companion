package com.dorosz.dropzone.client.healthbar;

import java.util.Locale;

public enum HealthBarDisplay {
    OFF,
    WHEN_FIGHTING,
    ALWAYS;

    public HealthBarDisplay next() {
        HealthBarDisplay[] all = values();
        return all[(this.ordinal() + 1) % all.length];
    }

    public String translationKey() {
        return "dropzone.health_bars." + this.name().toLowerCase(Locale.ROOT);
    }
}
