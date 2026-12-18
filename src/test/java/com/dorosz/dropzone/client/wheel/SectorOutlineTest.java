package com.dorosz.dropzone.client.wheel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SectorOutlineTest {
    private static final double CENTER_X = 200.0D;
    private static final double CENTER_Y = 150.0D;
    private static final double GAP = 3.0D;
    private static final double EPSILON = 1.0E-9D;

    private static double[] sector(double inner, double outer, double start, double end) {
        return SectorOutline.vertices(CENTER_X, CENTER_Y, inner, outer, start, end, GAP);
    }

    private static double distanceAcrossTheLine(double x, double y, double lineDegrees) {
        double radians = Math.toRadians(lineDegrees);
        double alongX = Math.sin(radians);
        double alongY = -Math.cos(radians);
        double offsetX = x - CENTER_X;
        double offsetY = y - CENTER_Y;
        return alongX * offsetY - alongY * offsetX;
    }

    private static double[] point(double[] vertices, int pairIndex, boolean outer) {
        int index = pairIndex * SectorOutline.VALUES_PER_STEP + (outer ? 2 : 0);
        return new double[] {vertices[index], vertices[index + 1]};
    }

    private static int pairCount(double[] vertices) {
        return vertices.length / SectorOutline.VALUES_PER_STEP;
    }

    @Test
    void theStartEdgeOfARingSliceIsAStraightLineHalfAGapFromTheRadialEdge() {
        double[] ring = sector(55.0D, 120.0D, -45.0D, 45.0D);
        double[] inner = point(ring, 0, false);
        double[] outer = point(ring, 0, true);
        assertEquals(Math.abs(GAP / 2.0D), Math.abs(distanceAcrossTheLine(inner[0], inner[1], -45.0D)), EPSILON);
        assertEquals(Math.abs(GAP / 2.0D), Math.abs(distanceAcrossTheLine(outer[0], outer[1], -45.0D)), EPSILON);
        assertEquals(distanceAcrossTheLine(inner[0], inner[1], -45.0D), distanceAcrossTheLine(outer[0], outer[1], -45.0D), EPSILON);
    }

    @Test
    void theEndEdgeOfARingSliceIsAlsoParallelToItsRadialEdge() {
        double[] ring = sector(55.0D, 120.0D, -45.0D, 45.0D);
        int last = pairCount(ring) - 1;
        double[] inner = point(ring, last, false);
        double[] outer = point(ring, last, true);
        assertEquals(distanceAcrossTheLine(inner[0], inner[1], 45.0D), distanceAcrossTheLine(outer[0], outer[1], 45.0D), EPSILON);
        assertEquals(GAP / 2.0D, Math.abs(distanceAcrossTheLine(outer[0], outer[1], 45.0D)), EPSILON);
    }

    @Test
    void twoNeighbouringSlicesAreSeparatedByExactlyTheGapAtEveryRadius() {
        double[] top = sector(55.0D, 120.0D, -45.0D, 45.0D);
        double[] right = sector(55.0D, 120.0D, 45.0D, 135.0D);
        int last = pairCount(top) - 1;
        for (boolean outer : new boolean[] {false, true}) {
            double[] fromTop = point(top, last, outer);
            double[] fromRight = point(right, 0, outer);
            double across = distanceAcrossTheLine(fromRight[0], fromRight[1], 45.0D) - distanceAcrossTheLine(fromTop[0], fromTop[1], 45.0D);
            assertEquals(GAP, Math.abs(across), EPSILON);
        }
    }

    @Test
    void aHubSegmentRunsToAPointJustPastTheCentreSoItsGapsStayTheSameWidthAllTheWay() {
        double[] hub = sector(0.0D, 50.0D, 0.0D, 90.0D);
        double[] first = point(hub, 0, false);
        double[] last = point(hub, pairCount(hub) - 1, false);
        assertEquals(first[0], last[0], EPSILON);
        assertEquals(first[1], last[1], EPSILON);
        assertEquals(GAP / 2.0D, Math.abs(distanceAcrossTheLine(first[0], first[1], 0.0D)), EPSILON);
        assertEquals(GAP / 2.0D, Math.abs(distanceAcrossTheLine(first[0], first[1], 90.0D)), EPSILON);
    }

    @Test
    void theDividerBetweenTwoHubSegmentsIsAConstantWidthBandNotAWedge() {
        double[] topRight = sector(0.0D, 50.0D, 0.0D, 90.0D);
        double[] topLeft = sector(0.0D, 50.0D, -90.0D, 0.0D);
        int last = pairCount(topLeft) - 1;
        double[] leftApex = point(topLeft, last, false);
        double[] rightApex = point(topRight, 0, false);
        double[] leftRim = point(topLeft, last, true);
        double[] rightRim = point(topRight, 0, true);
        double atCentre = Math.abs(distanceAcrossTheLine(rightApex[0], rightApex[1], 0.0D) - distanceAcrossTheLine(leftApex[0], leftApex[1], 0.0D));
        double atRim = Math.abs(distanceAcrossTheLine(rightRim[0], rightRim[1], 0.0D) - distanceAcrossTheLine(leftRim[0], leftRim[1], 0.0D));
        assertEquals(GAP, atCentre, EPSILON);
        assertEquals(GAP, atRim, EPSILON);
    }

    @Test
    void everyVertexOfASectorStaysInsideItsOwnRadialWedge() {
        double[] ring = sector(55.0D, 120.0D, 45.0D, 135.0D);
        for (int pair = 0; pair < pairCount(ring); pair++) {
            for (boolean outer : new boolean[] {false, true}) {
                double[] p = point(ring, pair, outer);
                assertTrue(Math.abs(distanceAcrossTheLine(p[0], p[1], 45.0D)) >= GAP / 2.0D - EPSILON);
                assertTrue(Math.abs(distanceAcrossTheLine(p[0], p[1], 135.0D)) >= GAP / 2.0D - EPSILON);
            }
        }
    }

    @Test
    void theOuterArcStaysAtTheOuterRadiusAndTheInnerArcAtTheInnerRadius() {
        double[] ring = sector(55.0D, 120.0D, -45.0D, 45.0D);
        for (int pair = 0; pair < pairCount(ring); pair++) {
            double[] inner = point(ring, pair, false);
            double[] outer = point(ring, pair, true);
            assertEquals(55.0D, Math.hypot(inner[0] - CENTER_X, inner[1] - CENTER_Y), EPSILON);
            assertEquals(120.0D, Math.hypot(outer[0] - CENTER_X, outer[1] - CENTER_Y), EPSILON);
        }
    }


    private static final double BORDER = 1.0D;
    private static final double BORDER_TOLERANCE = 1.0E-6D;
    private static final double CORNER_SLACK = 0.05D;

    private static double[] border(double inner, double outer, double start, double end) {
        return SectorOutline.borderTriangles(CENTER_X, CENTER_Y, inner, outer, start, end, GAP, BORDER);
    }

    private static double radiusOf(double[] triangles, int index) {
        return Math.hypot(triangles[index] - CENTER_X, triangles[index + 1] - CENTER_Y);
    }

    private static double degreesOf(double[] triangles, int index) {
        double degrees = Math.toDegrees(Math.atan2(triangles[index] - CENTER_X, -(triangles[index + 1] - CENTER_Y)));
        return degrees < 0.0D ? degrees + 360.0D : degrees;
    }

    @Test
    void everyBorderQuadHasTheRequestedThickness() {
        double[] triangles = border(55.0D, 120.0D, 36.0D, 108.0D);
        assertTrue(triangles.length >= SectorOutline.VALUES_PER_BORDER_EDGE * 4);
        assertEquals(0, triangles.length % SectorOutline.VALUES_PER_BORDER_EDGE);
        for (int quad = 0; quad < triangles.length; quad += SectorOutline.VALUES_PER_BORDER_EDGE) {
            double across = Math.hypot(triangles[quad + 2] - triangles[quad + 4], triangles[quad + 3] - triangles[quad + 5]);
            assertEquals(BORDER, across, BORDER_TOLERANCE, "quad at " + quad);
        }
    }

    @Test
    void theBorderOfARingSliceStaysInsideTheSliceItOutlines() {
        double[] triangles = border(55.0D, 120.0D, 36.0D, 108.0D);
        for (int index = 0; index < triangles.length; index += 2) {
            double radius = radiusOf(triangles, index);
            assertTrue(radius >= 55.0D - BORDER_TOLERANCE && radius <= 120.0D + CORNER_SLACK, "radius " + radius);
            double degrees = degreesOf(triangles, index);
            assertTrue(degrees >= 36.0D - BORDER_TOLERANCE && degrees <= 108.0D + BORDER_TOLERANCE, "angle " + degrees);
        }
    }

    @Test
    void theBorderOfAHubSegmentStaysInsideItAndCoversBothRadialEdgesAndTheArc() {
        double[] triangles = border(0.0D, 60.0D, 45.0D, 135.0D);
        boolean touchesTheOuterArc = false;
        for (int index = 0; index < triangles.length; index += 2) {
            double radius = radiusOf(triangles, index);
            assertTrue(radius <= 60.0D + CORNER_SLACK, "radius " + radius);
            double degrees = degreesOf(triangles, index);
            assertTrue(degrees >= 45.0D - BORDER_TOLERANCE && degrees <= 135.0D + BORDER_TOLERANCE, "angle " + degrees);
            touchesTheOuterArc |= Math.abs(radius - 60.0D) < BORDER_TOLERANCE;
        }
        assertTrue(touchesTheOuterArc, "the border must run along the outer arc");
        int arcQuads = (int) Math.ceil(90.0D / SectorOutline.STEP_DEGREES);
        assertTrue(triangles.length / SectorOutline.VALUES_PER_BORDER_EDGE >= arcQuads + 2);
    }

    @Test
    void theBorderRunsAlongTheInnerArcOfARingSliceToo() {
        double[] triangles = border(55.0D, 120.0D, 36.0D, 108.0D);
        boolean touchesTheInnerArc = false;
        boolean touchesTheOuterArc = false;
        for (int index = 0; index < triangles.length; index += 2) {
            double radius = radiusOf(triangles, index);
            touchesTheInnerArc |= Math.abs(radius - 55.0D) < BORDER_TOLERANCE;
            touchesTheOuterArc |= Math.abs(radius - 120.0D) < BORDER_TOLERANCE;
        }
        assertTrue(touchesTheInnerArc && touchesTheOuterArc);
    }

    @Test
    void theBorderIsTheSameWhicheverWayRoundTheSliceIsWound() {
        double[] clockwise = border(55.0D, 120.0D, 36.0D, 108.0D);
        double[] mirrored = SectorOutline.borderTriangles(CENTER_X, CENTER_Y, 55.0D, 120.0D, -108.0D, -36.0D, GAP, BORDER);
        assertEquals(clockwise.length, mirrored.length);
        for (int index = 0; index < mirrored.length; index += 2) {
            double radius = Math.hypot(mirrored[index] - CENTER_X, mirrored[index + 1] - CENTER_Y);
            assertTrue(radius >= 55.0D - BORDER_TOLERANCE && radius <= 120.0D + CORNER_SLACK, "radius " + radius);
        }
    }
}
