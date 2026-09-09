package com.dorosz.dropzone.social;

import java.util.NavigableMap;
import java.util.TreeMap;

public enum RelationshipTier {
    STRANGER(0),
    ACQUAINTANCE(50),
    FRIEND(150),
    CLOSE(350),
    BONDED(700);

    private static final NavigableMap<Integer, RelationshipTier> BY_MIN_POINTS = buildThresholds();

    private final int minPoints;

    RelationshipTier(int minPoints) {
        this.minPoints = minPoints;
    }

    private static NavigableMap<Integer, RelationshipTier> buildThresholds() {
        NavigableMap<Integer, RelationshipTier> thresholds = new TreeMap<>();
        for (RelationshipTier tier : values()) {
            thresholds.put(tier.minPoints, tier);
        }
        return thresholds;
    }

    public int minPoints() {
        return this.minPoints;
    }

    public static RelationshipTier fromPoints(int points) {
        return ThresholdLevels.levelFor(points, BY_MIN_POINTS, STRANGER);
    }
}
