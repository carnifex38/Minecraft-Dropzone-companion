package com.dorosz.dropzone.client.gui;

final class CompanionListRefreshClock {
    static final int INTERVAL_TICKS = 20;
    static final int AFTER_COMMAND_TICKS = 4;

    private int ticksUntilRequest = INTERVAL_TICKS;

    boolean tick() {
        if (--this.ticksUntilRequest > 0) {
            return false;
        }
        this.ticksUntilRequest = INTERVAL_TICKS;
        return true;
    }

    void requestSoon() {
        this.ticksUntilRequest = Math.min(this.ticksUntilRequest, AFTER_COMMAND_TICKS);
    }
}
