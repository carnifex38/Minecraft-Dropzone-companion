package com.dorosz.dropzone.growth.state;

public final class CombatXpShare {
    private CombatXpShare() {}

    public static int shareOf(int orbValue, double orbShare) {
        if (orbValue <= 0 || !(orbShare > 0.0D)) {
            return 0;
        }
        double share = Math.floor(orbValue * Math.min(orbShare, 1.0D));
        return (int) Math.min(share, Integer.MAX_VALUE);
    }

    public static boolean isWithin(double distanceSquared, int radius) {
        return radius >= 0 && distanceSquared <= (double) radius * radius;
    }
}
