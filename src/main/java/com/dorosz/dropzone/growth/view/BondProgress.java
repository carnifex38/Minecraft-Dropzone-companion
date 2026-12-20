package com.dorosz.dropzone.growth.view;

import com.dorosz.dropzone.social.RelationshipTier;

public record BondProgress(RelationshipTier tier, int pointsIntoTier, int pointsForNextTier) {
    public static BondProgress of(int points) {
        int clamped = Math.max(0, points);
        RelationshipTier tier = RelationshipTier.fromPoints(clamped);
        RelationshipTier[] tiers = RelationshipTier.values();
        if (tier.ordinal() == tiers.length - 1) {
            return new BondProgress(tier, clamped - tier.minPoints(), 0);
        }
        RelationshipTier next = tiers[tier.ordinal() + 1];
        return new BondProgress(tier, clamped - tier.minPoints(), next.minPoints() - tier.minPoints());
    }

    public boolean atTopTier() {
        return this.pointsForNextTier <= 0;
    }

    public double fractionToNextTier() {
        return this.atTopTier() ? 1.0D : (double) this.pointsIntoTier / this.pointsForNextTier;
    }
}
