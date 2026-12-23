package com.dorosz.dropzone.compat.bettercombat;

public final class SwingTiming {
    public static final float TICKS_PER_SECOND = 20.0F;

    private SwingTiming() {}

    public static float swingTicks(double attacksPerSecond) {
        return attacksPerSecond > 0.0D ? (float) (TICKS_PER_SECOND / attacksPerSecond) : TICKS_PER_SECOND;
    }

    public static int windUpTicks(float swingTicks, double windUpShare, float windUpPace) {
        return Math.max(1, Math.round((float) (swingTicks * shareBetweenZeroAndOne(windUpShare) * windUpPace)));
    }

    public static long comboMemoryTicks(float swingTicks, float swingsRemembered) {
        return (long) Math.ceil(swingTicks * Math.max(0.0F, swingsRemembered));
    }

    public static int comboStep(int swingsInThisCombo, int attacksInTheCombo) {
        return attacksInTheCombo <= 0 ? 0 : Math.floorMod(swingsInThisCombo, attacksInTheCombo);
    }

    public static float windUpPlaybackSpeed(int animationTicks, double windUpShare, int windUpTicks, float swingTicks) {
        double share = shareBetweenZeroAndOne(windUpShare);
        if (share <= 0.0D) {
            return followThroughPlaybackSpeed(animationTicks, windUpShare, windUpTicks, swingTicks);
        }
        return (float) (Math.max(1, animationTicks) * share / Math.max(1, windUpTicks));
    }

    public static float followThroughPlaybackSpeed(int animationTicks, double windUpShare, int windUpTicks, float swingTicks) {
        double share = shareBetweenZeroAndOne(windUpShare);
        if (share >= 1.0D) {
            return 1.0F;
        }
        float ticksAfterTheHit = Math.max(1.0F, swingTicks - Math.max(0, windUpTicks));
        return (float) (Math.max(1, animationTicks) * (1.0D - share) / ticksAfterTheHit);
    }

    private static double shareBetweenZeroAndOne(double share) {
        return Math.max(0.0D, Math.min(1.0D, share));
    }
}
