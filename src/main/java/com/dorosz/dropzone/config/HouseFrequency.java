package com.dorosz.dropzone.config;

public enum HouseFrequency {
    OFF(0, 0),
    RARE(34, 26),
    UNCOMMON(24, 16),
    COMMON(16, 8);

    public static final HouseFrequency DEFAULT = RARE;

    private final int spacingInChunks;
    private final int separationInChunks;

    HouseFrequency(int spacingInChunks, int separationInChunks) {
        this.spacingInChunks = spacingInChunks;
        this.separationInChunks = separationInChunks;
    }

    public boolean generates() {
        return this != OFF;
    }

    public int spacingInChunks() {
        return this.generates() ? this.spacingInChunks : DEFAULT.spacingInChunks;
    }

    public int separationInChunks() {
        return this.generates() ? this.separationInChunks : DEFAULT.separationInChunks;
    }
}
