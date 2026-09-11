package com.dorosz.dropzone.ai.formation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormationGeometryTest {
    private static final double EPSILON = 1.0E-9D;

    private static void assertOffset(double expectedX, double expectedZ, FormationGeometry.Offset actual) {
        assertEquals(expectedX, actual.x(), EPSILON);
        assertEquals(expectedZ, actual.z(), EPSILON);
    }

    @Test
    void headingSouthPutsTheRowBehindToTheNorth() {
        FormationGeometry.Heading south = new FormationGeometry.Heading(0.0D, 1.0D);

        assertOffset(0.0D, -1.0D, south.offsetFor(new FormationSlot(0, 1)));
        assertOffset(0.0D, -2.0D, south.offsetFor(new FormationSlot(0, 2)));
    }

    @Test
    void positiveColumnsAreOnTheOwnersRight() {
        FormationGeometry.Heading south = new FormationGeometry.Heading(0.0D, 1.0D);
        FormationGeometry.Heading east = new FormationGeometry.Heading(1.0D, 0.0D);

        assertOffset(-1.0D, 0.0D, south.offsetFor(new FormationSlot(1, 0)));
        assertOffset(0.0D, 1.0D, east.offsetFor(new FormationSlot(1, 0)));
    }

    @Test
    void headingEastRotatesTheWholeGrid() {
        FormationGeometry.Heading east = new FormationGeometry.Heading(1.0D, 0.0D);

        assertOffset(-1.0D, 0.0D, east.offsetFor(new FormationSlot(0, 1)));
        assertOffset(-1.0D, -1.0D, east.offsetFor(new FormationSlot(-1, 1)));
    }

    @Test
    void yawMatchesMinecraftsRotationConvention() {
        FormationGeometry.Heading south = FormationGeometry.Heading.fromYaw(0.0F);
        FormationGeometry.Heading west = FormationGeometry.Heading.fromYaw(90.0F);

        assertEquals(0.0D, south.dx(), EPSILON);
        assertEquals(1.0D, south.dz(), EPSILON);
        assertEquals(-1.0D, west.dx(), EPSILON);
        assertEquals(0.0D, west.dz(), EPSILON);
    }

    @Test
    void vectorsAreNormalisedAndAZeroVectorHasNoHeading() {
        FormationGeometry.Heading heading = FormationGeometry.Heading.fromVector(3.0D, 4.0D).orElseThrow();

        assertEquals(0.6D, heading.dx(), EPSILON);
        assertEquals(0.8D, heading.dz(), EPSILON);
        assertTrue(FormationGeometry.Heading.fromVector(0.0D, 0.0D).isEmpty());
    }
}
