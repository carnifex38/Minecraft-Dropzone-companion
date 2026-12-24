package com.dorosz.dropzone.compat.epicfight;

public final class CompanionStride {
    static final int REMEMBERED_STEPS = 15;
    static final int STILL_TICKS_BEFORE_STANDING = 4;
    static final double FARTHEST_STEP_BLOCKS = 0.75D;

    private final double[] recentSteps = new double[REMEMBERED_STEPS];
    private int nextSlot;
    private int stillTicks = STILL_TICKS_BEFORE_STANDING;

    public void record(double blocksCrossedThisTick) {
        if (blocksCrossedThisTick > FARTHEST_STEP_BLOCKS) {
            return;
        }
        this.recentSteps[this.nextSlot] = blocksCrossedThisTick;
        this.nextSlot = (this.nextSlot + 1) % REMEMBERED_STEPS;
        this.stillTicks = blocksCrossedThisTick > CompanionBodyMotion.MOVING_BLOCKS_PER_TICK
                ? 0
                : Math.min(this.stillTicks + 1, STILL_TICKS_BEFORE_STANDING);
    }

    public boolean isUnderWay() {
        return this.stillTicks < STILL_TICKS_BEFORE_STANDING;
    }

    public double usualBlocksPerTick() {
        double blocksCrossed = 0.0D;
        for (double step : this.recentSteps) {
            blocksCrossed += step;
        }
        return blocksCrossed / REMEMBERED_STEPS;
    }
}
