package com.dorosz.dropzone.entity;

public final class StaminaStrip {
    public static final int NO_STAMINA_PERCENT = -1;
    public static final int FULL_PERCENT = 100;
    public static final int HIGHEST_PERCENT_BELOW_FULL = FULL_PERCENT - 1;

    private StaminaStrip() {}

    public static int percentOf(float points, float most) {
        if (most <= 0.0F) {
            return NO_STAMINA_PERCENT;
        }
        if (points >= most) {
            return FULL_PERCENT;
        }
        int rounded = Math.round(points / most * FULL_PERCENT);
        return Math.max(0, Math.min(HIGHEST_PERCENT_BELOW_FULL, rounded));
    }

    public static boolean hasSomethingToShow(int percent) {
        return percent >= 0 && percent < FULL_PERCENT;
    }

    public static boolean isAStaminaReading(int percent) {
        return percent >= 0;
    }

    public static float fractionOf(int percent) {
        return Math.max(0, Math.min(FULL_PERCENT, percent)) / (float) FULL_PERCENT;
    }
}
