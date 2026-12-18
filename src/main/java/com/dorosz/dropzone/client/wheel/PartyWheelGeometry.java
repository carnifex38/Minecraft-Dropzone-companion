package com.dorosz.dropzone.client.wheel;

public final class PartyWheelGeometry {
    public static final int HUB_SEGMENT_COUNT = 4;
    public static final double DEAD_ZONE_FRACTION = 0.08D;
    public static final double HUB_FRACTION = 0.42D;

    private static final int DEGREES_PER_QUADRANT = 90;
    private static final int[] HUB_SEGMENT_BY_QUADRANT = {1, 3, 2, 0};

    private final double outerRadius;

    private PartyWheelGeometry(double outerRadius) {
        this.outerRadius = outerRadius;
    }

    public static PartyWheelGeometry forOuterRadius(double outerRadius) {
        return new PartyWheelGeometry(outerRadius);
    }

    public double outerRadius() {
        return this.outerRadius;
    }

    public double hubRadius() {
        return this.outerRadius * HUB_FRACTION;
    }

    public double deadZoneRadius() {
        return this.outerRadius * DEAD_ZONE_FRACTION;
    }

    public WheelHit hit(WheelOffset offset) {
        double length = offset.length();
        if (length < this.deadZoneRadius()) {
            return WheelHit.NONE;
        }
        double degrees = clockwiseDegreesFromUp(offset.dx(), offset.dy());
        if (length <= this.hubRadius()) {
            int quadrant = (int) Math.floor(degrees / DEGREES_PER_QUADRANT) % HUB_SEGMENT_COUNT;
            return WheelHit.hub(HUB_SEGMENT_BY_QUADRANT[quadrant]);
        }
        int sliceIndex = (int) Math.floor((degrees + PartyOrder.halfSliceDegrees()) / PartyOrder.sliceDegrees()) % PartyOrder.values().length;
        return WheelHit.order(PartyOrder.atSliceIndex(sliceIndex));
    }

    public static double clockwiseDegreesFromUp(double dx, double dy) {
        double degrees = Math.toDegrees(Math.atan2(dx, -dy));
        return degrees < 0.0D ? degrees + 360.0D : degrees;
    }

    public static double hubSegmentCenterDegrees(int hubSegment) {
        for (int quadrant = 0; quadrant < HUB_SEGMENT_BY_QUADRANT.length; quadrant++) {
            if (HUB_SEGMENT_BY_QUADRANT[quadrant] == hubSegment) {
                return quadrant * DEGREES_PER_QUADRANT + DEGREES_PER_QUADRANT / 2.0D;
            }
        }
        throw new IllegalArgumentException("no hub segment " + hubSegment);
    }
}
