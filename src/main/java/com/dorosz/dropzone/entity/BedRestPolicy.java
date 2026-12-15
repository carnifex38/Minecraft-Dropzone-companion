package com.dorosz.dropzone.entity;

public final class BedRestPolicy {
    public static final int REVIEW_INTERVAL_TICKS = 20;
    public static final int IDLE_TICKS_BEFORE_BED = 1800;
    public static final int KITCHEN_RECHECK_TICKS = 200;
    public static final int HEAL_INTERVAL_TICKS = 160;
    public static final float HEAL_PER_INTERVAL = 1.0F;
    public static final float RECOVERY_BEGINS_BELOW_HEALTH_FRACTION = 0.5F;

    private BedRestPolicy() {}

    public record Situation(
            boolean homeInDaylight,
            boolean outOfCombat,
            boolean notWorking,
            boolean ownerNotCalling,
            boolean nothingToEat
    ) {
        public static Situation allClear() {
            return new Situation(true, true, true, true, true);
        }
    }

    public static boolean canRecoverInBed(Situation situation) {
        return situation.homeInDaylight()
                && situation.outOfCombat()
                && situation.notWorking()
                && situation.ownerNotCalling()
                && situation.nothingToEat();
    }

    public static boolean isRecovering(boolean wasRecovering, float health, float maxHealth) {
        return health < maxHealth && (wasRecovering || health < maxHealth * RECOVERY_BEGINS_BELOW_HEALTH_FRACTION);
    }

    public static int calmTicksAfterReview(int calmTicks, boolean canRecover) {
        return canRecover ? Math.min(calmTicks + REVIEW_INTERVAL_TICKS, IDLE_TICKS_BEFORE_BED) : 0;
    }

    public static boolean isIdleLongEnough(int calmTicks) {
        return calmTicks >= IDLE_TICKS_BEFORE_BED;
    }

    public static int calmTicksWhenAKitchenCouldFeedHer() {
        return IDLE_TICKS_BEFORE_BED - KITCHEN_RECHECK_TICKS;
    }

    public static int regenProgressAfterATick(int progressTicks, boolean lyingAndWounded) {
        if (!lyingAndWounded || completesAnInterval(progressTicks)) {
            return 0;
        }
        return progressTicks + 1;
    }

    public static boolean completesAnInterval(int progressTicks) {
        return progressTicks + 1 >= HEAL_INTERVAL_TICKS;
    }

    public static int ticksToRecover(float missingHealth) {
        return (int) Math.ceil(missingHealth / HEAL_PER_INTERVAL) * HEAL_INTERVAL_TICKS;
    }
}
