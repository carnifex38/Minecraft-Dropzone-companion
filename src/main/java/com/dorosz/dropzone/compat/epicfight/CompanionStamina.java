package com.dorosz.dropzone.compat.epicfight;

public final class CompanionStamina {
    public static final float MOST = 15.0F;
    public static final int TICKS_AFTER_SPENDING_BEFORE_IT_REFILLS = 30;
    public static final float SHARE_OF_THE_MOST_REFILLED_EACH_TICK = 0.01F;
    public static final float PLAIN_REFILL_RATE = 1.0F;

    private float most = MOST;
    private float refillRate = PLAIN_REFILL_RATE;
    private float points = MOST;
    private int ticksUntilItRefills;

    public float points() {
        return this.points;
    }

    public float most() {
        return this.most;
    }

    public void setPoints(float points) {
        this.points = Math.max(0.0F, Math.min(this.most, points));
    }

    public void setLimits(float most, float refillRate) {
        this.most = most;
        this.refillRate = refillRate;
        this.points = Math.min(this.points, most);
    }

    public void give(float points) {
        this.setPoints(this.points + points);
    }

    public boolean covers(float cost) {
        return this.points >= cost;
    }

    public boolean pay(float cost) {
        this.holdTheRefillBack();
        if (!this.covers(cost)) {
            return false;
        }
        this.points = Math.max(0.0F, this.points - cost);
        return true;
    }

    public void holdTheRefillBack() {
        this.ticksUntilItRefills = TICKS_AFTER_SPENDING_BEFORE_IT_REFILLS;
    }

    public boolean isWaitingToRefill() {
        return this.ticksUntilItRefills > 0;
    }

    public void letItRefillNow() {
        this.ticksUntilItRefills = 0;
    }

    public void tick(boolean heldByAMove) {
        if (!heldByAMove && this.ticksUntilItRefills > 0) {
            this.ticksUntilItRefills--;
        }
        if (this.points < this.most && this.ticksUntilItRefills <= ticksOfTheWaitSkippedAt(this.refillRate)) {
            this.points = Math.min(this.most, this.points + refilledInOneTick(this.points, this.most, this.refillRate));
        }
    }

    public static int ticksOfTheWaitSkippedAt(float refillRate) {
        int thirtiethsRefilledEachSecond = (int) (TICKS_AFTER_SPENDING_BEFORE_IT_REFILLS * refillRate);
        if (thirtiethsRefilledEachSecond <= 0) {
            return 0;
        }
        return TICKS_AFTER_SPENDING_BEFORE_IT_REFILLS
                - TICKS_AFTER_SPENDING_BEFORE_IT_REFILLS * TICKS_AFTER_SPENDING_BEFORE_IT_REFILLS / thirtiethsRefilledEachSecond;
    }

    public static float refilledInOneTick(float points, float most, float refillRate) {
        float fullness = points / (most - points * 0.5F);
        return most * SHARE_OF_THE_MOST_REFILLED_EACH_TICK * (1.0F + fullness * fullness) * refillRate;
    }
}
