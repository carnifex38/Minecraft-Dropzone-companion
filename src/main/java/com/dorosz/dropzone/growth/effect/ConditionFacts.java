package com.dorosz.dropzone.growth.effect;

public record ConditionFacts(
        double selfHealthFraction,
        double targetMaxHealth,
        boolean firstHitOnTarget,
        double ownerDistanceSquared,
        boolean outOfCombat
) {
    public static final double NO_OWNER_DISTANCE = Double.POSITIVE_INFINITY;

    public static ConditionFacts forTick(double selfHealthFraction, double ownerDistanceSquared, boolean outOfCombat) {
        return new ConditionFacts(selfHealthFraction, 0.0D, false, ownerDistanceSquared, outOfCombat);
    }
}
