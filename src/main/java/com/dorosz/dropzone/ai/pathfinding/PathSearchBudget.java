package com.dorosz.dropzone.ai.pathfinding;

public final class PathSearchBudget {
    public static final int NAVIGATION_NODES_PER_BLOCK = 48;
    public static final int MIN_NAVIGATION_NODES = 384;
    public static final int MAX_NAVIGATION_NODES = 3072;
    public static final int BED_WALK_NODES = 1536;
    public static final int DEGRADED_NODES = 256;
    public static final long MAX_NANOS_PER_TICK = 3_000_000L;

    private static long currentTick = Long.MIN_VALUE;
    private static long spentNanos;
    private static int searches;
    private static int degradedSearches;

    private PathSearchBudget() {}

    public static int navigationVisitLimit(double targetDistance) {
        double scaled = targetDistance * NAVIGATION_NODES_PER_BLOCK;
        return (int) Math.max(MIN_NAVIGATION_NODES, Math.min(MAX_NAVIGATION_NODES, scaled));
    }

    public static int navigationVisitLimit(double targetDistance, int minimumNodes) {
        return Math.max(minimumNodes, navigationVisitLimit(targetDistance));
    }

    public static boolean isExhausted(long tick) {
        roll(tick);
        return spentNanos >= MAX_NANOS_PER_TICK;
    }

    public static void charge(long tick, long nanos, boolean degraded) {
        roll(tick);
        spentNanos += nanos;
        searches++;
        if (degraded) {
            degradedSearches++;
        }
    }

    public static int searchesThisTick(long tick) {
        roll(tick);
        return searches;
    }

    public static int degradedSearchesThisTick(long tick) {
        roll(tick);
        return degradedSearches;
    }

    public static long spentNanosThisTick(long tick) {
        roll(tick);
        return spentNanos;
    }

    public static void reset() {
        currentTick = Long.MIN_VALUE;
        spentNanos = 0L;
        searches = 0;
        degradedSearches = 0;
    }

    private static void roll(long tick) {
        if (tick != currentTick) {
            currentTick = tick;
            spentNanos = 0L;
            searches = 0;
            degradedSearches = 0;
        }
    }
}
