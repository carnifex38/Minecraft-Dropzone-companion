package com.dorosz.dropzone.ai.work;

public final class TickThrottle {
    private long lastTick;

    public TickThrottle() {
        this(0L);
    }

    public TickThrottle(long initialOffsetTicks) {
        this.lastTick = -initialOffsetTicks;
    }

    public boolean ready(long now, long intervalTicks) {
        if (now - this.lastTick < intervalTicks) {
            return false;
        }
        this.lastTick = now;
        return true;
    }

    public void forceReady() {
        this.lastTick = Long.MIN_VALUE / 2;
    }
}
