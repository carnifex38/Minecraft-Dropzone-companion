package com.dorosz.dropzone.client.healthbar;

public final class HealthBarPalette {
    public static final int BORDER = 0xE6000000;
    public static final int TRACK = 0xB0181818;
    public static final int RECENT_DAMAGE = 0xFFF2E3B8;
    public static final int MANA = 0xFF3F83F0;

    static final int GREEN = 0xFF58C444;
    static final int AMBER = 0xFFF0B429;
    static final int RED = 0xFFD93A2E;
    static final float GREEN_FROM_FRACTION = 0.6F;
    static final float AMBER_AT_FRACTION = 0.35F;
    static final float RED_UP_TO_FRACTION = 0.15F;
    static final int STAMINA_FULL = 0xFFF2DE4A;
    static final int STAMINA_SPENT = 0xFFE8562F;

    private HealthBarPalette() {}

    public static int fill(float fraction) {
        if (fraction >= GREEN_FROM_FRACTION) {
            return GREEN;
        }
        if (fraction >= AMBER_AT_FRACTION) {
            return blend(AMBER, GREEN, (fraction - AMBER_AT_FRACTION) / (GREEN_FROM_FRACTION - AMBER_AT_FRACTION));
        }
        if (fraction > RED_UP_TO_FRACTION) {
            return blend(RED, AMBER, (fraction - RED_UP_TO_FRACTION) / (AMBER_AT_FRACTION - RED_UP_TO_FRACTION));
        }
        return RED;
    }

    public static int stamina(float fraction) {
        return blend(STAMINA_SPENT, STAMINA_FULL, Math.max(0.0F, Math.min(1.0F, fraction)));
    }

    private static int blend(int from, int to, float amount) {
        return channel(from, to, amount, 24) | channel(from, to, amount, 16) | channel(from, to, amount, 8) | channel(from, to, amount, 0);
    }

    private static int channel(int from, int to, float amount, int shift) {
        int start = (from >>> shift) & 0xFF;
        int end = (to >>> shift) & 0xFF;
        return Math.round(start + (end - start) * amount) << shift;
    }
}
