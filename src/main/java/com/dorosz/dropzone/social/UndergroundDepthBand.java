package com.dorosz.dropzone.social;

public enum UndergroundDepthBand {
    SHALLOW,
    MID,
    DEEP,
    EXTREME;

    private static final int SHALLOW_MIN_Y = 40;
    private static final int DEEP_MAX_Y = 0;
    private static final long LONG_DURATION_TICKS = 12000L;

    public static UndergroundDepthBand classify(int deepestY, long durationTicks) {
        if (deepestY >= SHALLOW_MIN_Y) {
            return SHALLOW;
        }
        if (deepestY >= DEEP_MAX_Y) {
            return MID;
        }
        return durationTicks >= LONG_DURATION_TICKS ? EXTREME : DEEP;
    }
}
