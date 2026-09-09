package com.dorosz.dropzone.social;

import java.util.Locale;
import java.util.NavigableMap;
import java.util.TreeMap;

public enum DefeatMilestone {
    NONE(0),
    FIRST(1),
    SEASONED(5),
    HARDENED(10),
    UNSTOPPABLE(20);

    private static final NavigableMap<Integer, DefeatMilestone> BY_MIN_COUNT = buildThresholds();

    private final int minCount;

    DefeatMilestone(int minCount) {
        this.minCount = minCount;
    }

    private static NavigableMap<Integer, DefeatMilestone> buildThresholds() {
        NavigableMap<Integer, DefeatMilestone> thresholds = new TreeMap<>();
        for (DefeatMilestone milestone : values()) {
            thresholds.put(milestone.minCount, milestone);
        }
        return thresholds;
    }

    public int minCount() {
        return this.minCount;
    }

    public String triggerKey() {
        return "event.defeat_milestone_" + this.name().toLowerCase(Locale.ROOT);
    }

    public static DefeatMilestone fromCount(int count) {
        return ThresholdLevels.levelFor(count, BY_MIN_COUNT, NONE);
    }
}
