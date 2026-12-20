package com.dorosz.dropzone.growth.effect;

public record EffectConditions(
        double selfHealthBelow,
        double targetMaxHealthAtLeast,
        boolean firstHitOnTarget,
        double nearOwnerRadius,
        boolean outOfCombat
) {
    public static final double UNSET = -1.0D;
    public static final EffectConditions NONE = new EffectConditions(UNSET, UNSET, false, UNSET, false);

    public boolean isUnconditional() {
        return this.equals(NONE);
    }

    public boolean usesOwnerDistance() {
        return this.nearOwnerRadius != UNSET;
    }

    public boolean holds(ConditionFacts facts) {
        if (this.selfHealthBelow != UNSET && !(facts.selfHealthFraction() < this.selfHealthBelow)) {
            return false;
        }
        if (this.targetMaxHealthAtLeast != UNSET && !(facts.targetMaxHealth() >= this.targetMaxHealthAtLeast)) {
            return false;
        }
        if (this.firstHitOnTarget && !facts.firstHitOnTarget()) {
            return false;
        }
        if (this.nearOwnerRadius != UNSET && !(facts.ownerDistanceSquared() <= this.nearOwnerRadius * this.nearOwnerRadius)) {
            return false;
        }
        return !this.outOfCombat || facts.outOfCombat();
    }
}
