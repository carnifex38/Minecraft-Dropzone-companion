package com.dorosz.dropzone.entity;

import net.minecraft.nbt.CompoundTag;

public final class DefeatRecovery {
    public static final int SUMMON_WAIT_WITH_HOME_TICKS = 20 * 60;
    public static final int SUMMON_WAIT_WITHOUT_HOME_TICKS = 20 * 120;
    private static final int TICKS_PER_SECOND = 20;
    private static final int SECONDS_PER_MINUTE = 60;
    private static final String SUMMON_READY_AT_TAG = "SummonReadyAt";
    private static final String AWAY_TAG = "AwayRecovering";

    private long summonReadyAt;
    private boolean away;

    public boolean isAway() {
        return this.away;
    }

    public long summonReadyAt() {
        return this.summonReadyAt;
    }

    public void recoverAtHome(long gameTime, int summonWaitTicks) {
        this.away = false;
        this.summonReadyAt = gameTime + summonWaitTicks;
    }

    public void goAway(long gameTime, int summonWaitTicks) {
        this.away = true;
        this.summonReadyAt = gameTime + summonWaitTicks;
    }

    public void comeBack() {
        this.away = false;
    }

    public void waitUntil(long gameTime) {
        this.summonReadyAt = gameTime;
    }

    public static long ticksUntilSummon(long summonReadyAt, long gameTime) {
        return Math.max(0L, summonReadyAt - gameTime);
    }

    public static String clock(long ticks) {
        long seconds = (Math.max(0L, ticks) + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND;
        long remainder = seconds % SECONDS_PER_MINUTE;
        return seconds / SECONDS_PER_MINUTE + ":" + (remainder < 10 ? "0" : "") + remainder;
    }

    void save(CompoundTag tag) {
        if (this.summonReadyAt != 0L) {
            tag.putLong(SUMMON_READY_AT_TAG, this.summonReadyAt);
        }
        if (this.away) {
            tag.putBoolean(AWAY_TAG, true);
        }
    }

    void load(CompoundTag tag) {
        this.summonReadyAt = tag.getLong(SUMMON_READY_AT_TAG);
        this.away = tag.getBoolean(AWAY_TAG);
    }
}
