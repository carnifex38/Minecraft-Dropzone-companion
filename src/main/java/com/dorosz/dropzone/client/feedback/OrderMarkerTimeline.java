package com.dorosz.dropzone.client.feedback;

import com.dorosz.dropzone.homebase.PartyFeedbackKind;

public final class OrderMarkerTimeline {
    public static final int MOVE_LIFETIME_TICKS = 100;
    public static final int ATTACK_LIFETIME_TICKS = 80;
    public static final int MINE_LIFETIME_TICKS = 600;
    public static final float RISE_TICKS = 6.0F;
    public static final float FALL_TICKS = 20.0F;
    public static final float PULSE_PERIOD_TICKS = 16.0F;
    public static final float PULSE_FLOOR = 0.6F;
    public static final float MIN_VISIBLE_INTENSITY = 0.02F;

    private OrderMarkerTimeline() {}

    public static int lifetimeTicks(PartyFeedbackKind kind) {
        return switch (kind) {
            case MOVE -> MOVE_LIFETIME_TICKS;
            case ATTACK -> ATTACK_LIFETIME_TICKS;
            case MINE -> MINE_LIFETIME_TICKS;
            case RELEASE -> 0;
        };
    }

    public static boolean hasExpired(PartyFeedbackKind kind, long ageTicks) {
        return ageTicks < 0L || ageTicks >= lifetimeTicks(kind);
    }

    public static float intensity(float ageTicks, int lifetimeTicks) {
        if (ageTicks <= 0.0F || ageTicks >= lifetimeTicks) {
            return 0.0F;
        }
        float rising = Math.min(1.0F, ageTicks / RISE_TICKS);
        float falling = Math.min(1.0F, (lifetimeTicks - ageTicks) / FALL_TICKS);
        float linear = Math.min(rising, falling);
        return linear * linear * (3.0F - 2.0F * linear);
    }

    public static boolean isVisible(PartyFeedbackKind kind, float ageTicks) {
        return intensity(ageTicks, lifetimeTicks(kind)) > MIN_VISIBLE_INTENSITY;
    }

    public static float pulse(float ageTicks) {
        float wave = 0.5F + 0.5F * (float) Math.sin(ageTicks * (2.0D * Math.PI / PULSE_PERIOD_TICKS));
        return PULSE_FLOOR + (1.0F - PULSE_FLOOR) * wave;
    }
}
