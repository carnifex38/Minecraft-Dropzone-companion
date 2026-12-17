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
}
