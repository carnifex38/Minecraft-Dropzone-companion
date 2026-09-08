package com.dorosz.dropzone.social;

import java.util.Locale;

public enum GiftAffinity {
    HATED(-20, 0xFF9E2E2E),
    DISLIKED(-8, 0xFFBF8F3F),
    NEUTRAL(3, 0xFF8C8C8C),
    LIKED(10, 0xFF7FBF7F),
    LOVED(20, 0xFF2E8B2E);

    private final int pointDelta;
    private final int displayColor;

    GiftAffinity(int pointDelta, int displayColor) {
        this.pointDelta = pointDelta;
        this.displayColor = displayColor;
    }

    public int pointDelta() {
        return this.pointDelta;
    }

    public int displayColor() {
        return this.displayColor;
    }

    public String labelKey() {
        return "dropzone.gift_affinity." + this.name().toLowerCase(Locale.ROOT);
    }
}
