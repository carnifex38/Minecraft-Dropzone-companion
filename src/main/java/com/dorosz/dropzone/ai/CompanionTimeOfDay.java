package com.dorosz.dropzone.ai;

import net.minecraft.world.level.Level;

public final class CompanionTimeOfDay {
    private CompanionTimeOfDay() {}

    private static final long NIGHT_START_TICK = 13000L;
    private static final long DAY_LENGTH_TICKS = 24000L;

    public static boolean isNight(Level level) {
        return level.getDayTime() % DAY_LENGTH_TICKS >= NIGHT_START_TICK;
    }
}
