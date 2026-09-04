package com.dorosz.dropzone.ai.work;

public final class TickThrottle {
    private final long phaseOffsetTicks;
    private long lastReadyTick = Long.MIN_VALUE;

    public TickThrottle() {
        this(0L);
    }

    public TickThrottle(long phaseOffsetTicks) {
        this.phaseOffsetTicks = phaseOffsetTicks;
    }

    public boolean ready(long now, long intervalTicks) {
        if (this.lastReadyTick != Long.MIN_VALUE && now - this.lastReadyTick < intervalTicks) {
            return false;
        }
        this.lastReadyTick = now - Math.floorMod(now + this.phaseOffsetTicks, intervalTicks);
        return true;
    }
}
