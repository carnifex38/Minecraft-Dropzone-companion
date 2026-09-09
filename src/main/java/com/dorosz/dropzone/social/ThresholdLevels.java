package com.dorosz.dropzone.social;

import java.util.Map;
import java.util.NavigableMap;

public final class ThresholdLevels {
    private ThresholdLevels() {}

    public static <T> T levelFor(int value, NavigableMap<Integer, T> thresholds, T baseline) {
        Map.Entry<Integer, T> entry = thresholds.floorEntry(value);
        return entry != null ? entry.getValue() : baseline;
    }
}
