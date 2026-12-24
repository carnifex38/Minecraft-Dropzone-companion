package com.dorosz.dropzone.sparring;

import com.dorosz.dropzone.growth.GrowthMeter;

public enum SparringTalents {
    COMBAT_ONLY,
    ALL,
    OFF;

    public static final SparringTalents DEFAULT = COMBAT_ONLY;

    public boolean allows(GrowthMeter meter) {
        return switch (this) {
            case ALL -> true;
            case COMBAT_ONLY -> meter == GrowthMeter.COMBAT_LEVEL;
            case OFF -> false;
        };
    }

    public SparringTalents next() {
        return values()[(this.ordinal() + 1) % values().length];
    }

    public static boolean isAllowed(int index) {
        return index >= 0 && index < values().length;
    }

    public static SparringTalents byIndex(int index) {
        return isAllowed(index) ? values()[index] : DEFAULT;
    }

    public static SparringTalents byName(String name) {
        for (SparringTalents talents : values()) {
            if (talents.name().equals(name)) {
                return talents;
            }
        }
        return DEFAULT;
    }
}
