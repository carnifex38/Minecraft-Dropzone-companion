package com.dorosz.dropzone.client.wheel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PartyWheelGeometryTest {
    private static final PartyWheelGeometry WHEEL = PartyWheelGeometry.forOuterRadius(100.0D);
    private static final double HUB_DISTANCE = 30.0D;
    private static final double RING_DISTANCE = 80.0D;

    @Test
    void theCentreOfTheWheelHitsNothing() {
        assertEquals(WheelHit.NONE, WHEEL.hit(WheelOffset.ZERO));
        assertEquals(WheelHit.NONE, WHEEL.hit(new WheelOffset(3.0D, -3.0D)));
    }

    @Test
    void theFourCardinalDirectionsOutsideTheHubPickTheFourOrdersClockwiseFromTheTop() {
        assertEquals(WheelHit.order(PartyOrder.ATTACK), WHEEL.hit(new WheelOffset(0.0D, -RING_DISTANCE)));
        assertEquals(WheelHit.order(PartyOrder.FOLLOW), WHEEL.hit(new WheelOffset(RING_DISTANCE, 0.0D)));
        assertEquals(WheelHit.order(PartyOrder.HOLD), WHEEL.hit(new WheelOffset(0.0D, RING_DISTANCE)));
        assertEquals(WheelHit.order(PartyOrder.STANCE), WHEEL.hit(new WheelOffset(-RING_DISTANCE, 0.0D)));
    }

    @Test
    void theFourDiagonalsInsideTheHubPickAllThenTheThreeCompanionsInReadingOrder() {
        double d = HUB_DISTANCE / Math.sqrt(2.0D);
        assertEquals(WheelHit.hub(0), WHEEL.hit(new WheelOffset(-d, -d)));
        assertEquals(WheelHit.hub(1), WHEEL.hit(new WheelOffset(d, -d)));
        assertEquals(WheelHit.hub(2), WHEEL.hit(new WheelOffset(-d, d)));
        assertEquals(WheelHit.hub(3), WHEEL.hit(new WheelOffset(d, d)));
    }

    @Test
    void anOrderSliceSpansFortyFiveDegreesEitherSideOfItsDirection() {
        double justInside = Math.toRadians(44.0D);
        double justOutside = Math.toRadians(46.0D);
        assertEquals(PartyOrder.ATTACK, WHEEL.hit(new WheelOffset(Math.sin(justInside) * RING_DISTANCE, -Math.cos(justInside) * RING_DISTANCE)).order());
        assertEquals(PartyOrder.FOLLOW, WHEEL.hit(new WheelOffset(Math.sin(justOutside) * RING_DISTANCE, -Math.cos(justOutside) * RING_DISTANCE)).order());
        double justLeftOfUp = Math.toRadians(-44.0D);
        assertEquals(PartyOrder.ATTACK, WHEEL.hit(new WheelOffset(Math.sin(justLeftOfUp) * RING_DISTANCE, -Math.cos(justLeftOfUp) * RING_DISTANCE)).order());
    }

    @Test
    void theHubEndsWhereTheOrderRingBegins() {
        double hub = WHEEL.hubRadius();
        assertEquals(WheelHit.Region.HUB, WHEEL.hit(new WheelOffset(0.0D, -(hub - 0.5D))).region());
        assertEquals(WheelHit.Region.ORDER, WHEEL.hit(new WheelOffset(0.0D, -(hub + 0.5D))).region());
    }

    @Test
    void hubSegmentsSitOnTheDiagonalsWhileOrderSlicesSitOnTheCardinals() {
        assertEquals(315.0D, PartyWheelGeometry.hubSegmentCenterDegrees(0));
        assertEquals(45.0D, PartyWheelGeometry.hubSegmentCenterDegrees(1));
        assertEquals(225.0D, PartyWheelGeometry.hubSegmentCenterDegrees(2));
        assertEquals(135.0D, PartyWheelGeometry.hubSegmentCenterDegrees(3));
        assertEquals(0, PartyOrder.ATTACK.centerDegreesClockwiseFromUp());
        assertEquals(90, PartyOrder.FOLLOW.centerDegreesClockwiseFromUp());
        assertEquals(180, PartyOrder.HOLD.centerDegreesClockwiseFromUp());
        assertEquals(270, PartyOrder.STANCE.centerDegreesClockwiseFromUp());
        assertThrows(IllegalArgumentException.class, () -> PartyWheelGeometry.hubSegmentCenterDegrees(4));
    }

    @Test
    void anglesAreMeasuredClockwiseFromStraightUp() {
        assertEquals(0.0D, PartyWheelGeometry.clockwiseDegreesFromUp(0.0D, -1.0D), 1.0E-9D);
        assertEquals(90.0D, PartyWheelGeometry.clockwiseDegreesFromUp(1.0D, 0.0D), 1.0E-9D);
        assertEquals(180.0D, PartyWheelGeometry.clockwiseDegreesFromUp(0.0D, 1.0D), 1.0E-9D);
        assertEquals(270.0D, PartyWheelGeometry.clockwiseDegreesFromUp(-1.0D, 0.0D), 1.0E-9D);
    }

    @Test
    void theRadiiScaleWithTheOuterRadius() {
        PartyWheelGeometry small = PartyWheelGeometry.forOuterRadius(50.0D);
        assertEquals(50.0D * PartyWheelGeometry.HUB_FRACTION, small.hubRadius(), 1.0E-9D);
        assertEquals(50.0D * PartyWheelGeometry.DEAD_ZONE_FRACTION, small.deadZoneRadius(), 1.0E-9D);
    }
}
