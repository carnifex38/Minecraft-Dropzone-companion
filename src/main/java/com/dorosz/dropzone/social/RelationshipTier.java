package com.dorosz.dropzone.social;

public enum RelationshipTier {
    STRANGER(0),
    ACQUAINTANCE(50),
    FRIEND(150),
    CLOSE(350),
    BONDED(700);

    private final int minPoints;

    RelationshipTier(int minPoints) {
        this.minPoints = minPoints;
    }

    public int minPoints() {
        return this.minPoints;
    }

    public static RelationshipTier fromPoints(int points) {
        RelationshipTier result = STRANGER;
        for (RelationshipTier tier : values()) {
            if (points >= tier.minPoints) {
                result = tier;
            }
        }
        return result;
    }
}
