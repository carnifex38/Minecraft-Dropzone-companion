package com.dorosz.dropzone.ai.pathfinding;

public final class StraightLane {
    private StraightLane() {}

    public static final double HALF_WIDTH = 0.5D;
    private static final double SHARED_EDGE_TOLERANCE = 1.0E-4D;
    private static final double SHORTEST_LANE_WITH_A_DIRECTION = 1.0E-6D;

    @FunctionalInterface
    public interface ColumnTest {
        boolean passes(int x, int z);
    }

    public static boolean everyColumnPasses(double fromX, double fromZ, double toX, double toZ, ColumnTest test) {
        return everyColumnPasses(fromX, fromZ, toX, toZ, HALF_WIDTH, test);
    }

    public static boolean everyColumnPasses(
            double fromX, double fromZ, double toX, double toZ, double halfWidth, ColumnTest test
    ) {
        double runX = toX - fromX;
        double runZ = toZ - fromZ;
        double length = Math.sqrt(runX * runX + runZ * runZ);
        if (length < SHORTEST_LANE_WITH_A_DIRECTION) {
            return test.passes(floor(fromX), floor(fromZ));
        }
        double alongX = runX / length;
        double alongZ = runZ / length;
        boolean xIsTheLongAxis = Math.abs(runX) >= Math.abs(runZ);
        double fromLong = xIsTheLongAxis ? fromX : fromZ;
        double fromShort = xIsTheLongAxis ? fromZ : fromX;
        double alongLong = xIsTheLongAxis ? alongX : alongZ;
        double alongShort = xIsTheLongAxis ? alongZ : alongX;
        double shortPerLong = alongShort / alongLong;
        double reachAcross = halfWidth / Math.abs(alongLong);
        double endPad = halfWidth * Math.abs(alongShort);
        double toLong = fromLong + alongLong * length;
        double lowLong = Math.min(fromLong, toLong) - endPad;
        double highLong = Math.max(fromLong, toLong) + endPad;
        int firstSlab = floor(lowLong + SHARED_EDGE_TOLERANCE);
        int lastSlab = floor(highLong - SHARED_EDGE_TOLERANCE);
        boolean ascending = toLong >= fromLong;
        double lowX = Math.min(fromX, toX) - halfWidth * Math.abs(alongZ) + SHARED_EDGE_TOLERANCE;
        double highX = Math.max(fromX, toX) + halfWidth * Math.abs(alongZ) - SHARED_EDGE_TOLERANCE;
        double lowZ = Math.min(fromZ, toZ) - halfWidth * Math.abs(alongX) + SHARED_EDGE_TOLERANCE;
        double highZ = Math.max(fromZ, toZ) + halfWidth * Math.abs(alongX) - SHARED_EDGE_TOLERANCE;
        int slabs = lastSlab - firstSlab + 1;
        for (int step = 0; step < slabs; step++) {
            int slab = ascending ? firstSlab + step : lastSlab - step;
            double slabLow = Math.max(slab, lowLong);
            double slabHigh = Math.min(slab + 1.0D, highLong);
            double shortAtLow = fromShort + (slabLow - fromLong) * shortPerLong;
            double shortAtHigh = fromShort + (slabHigh - fromLong) * shortPerLong;
            int firstAcross = floor(Math.min(shortAtLow, shortAtHigh) - reachAcross + SHARED_EDGE_TOLERANCE);
            int lastAcross = floor(Math.max(shortAtLow, shortAtHigh) + reachAcross - SHARED_EDGE_TOLERANCE);
            for (int across = firstAcross; across <= lastAcross; across++) {
                int x = xIsTheLongAxis ? slab : across;
                int z = xIsTheLongAxis ? across : slab;
                boolean insideTheLaneBounds = x + 1 > lowX && x < highX && z + 1 > lowZ && z < highZ;
                if (insideTheLaneBounds && liesBetweenTheEnds(fromX, fromZ, alongX, alongZ, length, x, z) && !test.passes(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean liesBetweenTheEnds(double fromX, double fromZ, double alongX, double alongZ, double length, int x, int z) {
        double lowestAlong = Double.MAX_VALUE;
        double highestAlong = -Double.MAX_VALUE;
        for (int corner = 0; corner < 4; corner++) {
            double along = (x + (corner & 1) - fromX) * alongX + (z + (corner >> 1) - fromZ) * alongZ;
            lowestAlong = Math.min(lowestAlong, along);
            highestAlong = Math.max(highestAlong, along);
        }
        return highestAlong > SHARED_EDGE_TOLERANCE && lowestAlong < length - SHARED_EDGE_TOLERANCE;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
