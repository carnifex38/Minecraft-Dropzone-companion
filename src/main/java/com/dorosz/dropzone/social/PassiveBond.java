package com.dorosz.dropzone.social;

public final class PassiveBond {
    public static final int TICKS_PER_POINT = 1200;
    public static final int POINTS_PER_WINDOW = 12;
    public static final long WINDOW_TICKS = 24000L;
    public static final int MAX_ELAPSED_TICKS = 80;
    public static final double MAX_DISTANCE_BLOCKS = 24.0;

    public record Circumstances(
            boolean following,
            boolean asleep,
            boolean ownerAlive,
            boolean ownerSpectating,
            double ownerDistanceSquared
    ) {
        public boolean together() {
            return this.following
                    && !this.asleep
                    && this.ownerAlive
                    && !this.ownerSpectating
                    && this.ownerDistanceSquared <= MAX_DISTANCE_BLOCKS * MAX_DISTANCE_BLOCKS;
        }
    }

    private static final int SAVED_VALUES = 3;
    private static final long NO_PREVIOUS_PASS = Long.MIN_VALUE;

    private long windowIndex;
    private int pointsInWindow;
    private int accruedTicks;
    private long lastPassTick = NO_PREVIOUS_PASS;

    public int pass(long gameTime, boolean together) {
        long window = Math.floorDiv(gameTime, WINDOW_TICKS);
        if (window != this.windowIndex) {
            this.windowIndex = window;
            this.pointsInWindow = 0;
        }
        long elapsed = this.lastPassTick == NO_PREVIOUS_PASS
                ? 0L
                : Math.min(MAX_ELAPSED_TICKS, Math.max(0L, gameTime - this.lastPassTick));
        this.lastPassTick = gameTime;
        if (!together || this.pointsInWindow >= POINTS_PER_WINDOW) {
            return 0;
        }
        this.accruedTicks += (int) elapsed;
        int earned = Math.min(this.accruedTicks / TICKS_PER_POINT, POINTS_PER_WINDOW - this.pointsInWindow);
        this.accruedTicks -= earned * TICKS_PER_POINT;
        this.pointsInWindow += earned;
        if (this.pointsInWindow >= POINTS_PER_WINDOW) {
            this.accruedTicks = 0;
        }
        return earned;
    }

    public boolean isFresh() {
        return this.windowIndex == 0L && this.pointsInWindow == 0 && this.accruedTicks == 0;
    }

    public void reset() {
        this.windowIndex = 0L;
        this.pointsInWindow = 0;
        this.accruedTicks = 0;
        this.lastPassTick = NO_PREVIOUS_PASS;
    }

    public long[] toArray() {
        return new long[] {this.windowIndex, this.pointsInWindow, this.accruedTicks};
    }

    public void restore(long[] saved) {
        this.reset();
        if (saved == null || saved.length != SAVED_VALUES) {
            return;
        }
        this.windowIndex = saved[0];
        this.pointsInWindow = (int) Math.max(0L, Math.min(POINTS_PER_WINDOW, saved[1]));
        this.accruedTicks = (int) Math.max(0L, Math.min(TICKS_PER_POINT - 1, saved[2]));
    }
}
