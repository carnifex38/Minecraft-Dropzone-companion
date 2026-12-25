package com.dorosz.dropzone.social;

public final class DailyGiftAllowance {
    public static final int GIFTS_THAT_RAISE_THE_BOND_EACH_DAY = 5;
    public static final long TICKS_IN_A_DAY = 24000L;

    private long day = Long.MIN_VALUE;
    private int giftsCounted;

    public static long dayOf(long dayTime) {
        return Math.floorDiv(dayTime, TICKS_IN_A_DAY);
    }

    public boolean hasRoomOn(long today) {
        return this.day != today || this.giftsCounted < GIFTS_THAT_RAISE_THE_BOND_EACH_DAY;
    }

    public void countOneOn(long today) {
        if (this.day != today) {
            this.day = today;
            this.giftsCounted = 0;
        }
        this.giftsCounted++;
    }

    public int leftOn(long today) {
        return this.day != today ? GIFTS_THAT_RAISE_THE_BOND_EACH_DAY : Math.max(0, GIFTS_THAT_RAISE_THE_BOND_EACH_DAY - this.giftsCounted);
    }

    public void startAfresh() {
        this.day = Long.MIN_VALUE;
        this.giftsCounted = 0;
    }

    public long savedDay() {
        return this.day;
    }

    public int savedCount() {
        return this.giftsCounted;
    }

    public void restore(long savedDay, int savedCount) {
        this.day = savedDay;
        this.giftsCounted = Math.max(0, savedCount);
    }
}
