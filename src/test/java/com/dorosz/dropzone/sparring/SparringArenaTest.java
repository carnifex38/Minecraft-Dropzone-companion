package com.dorosz.dropzone.sparring;

import com.dorosz.dropzone.sparring.SparringArena.Shape;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SparringArenaTest {
    @Test
    void aSquareArenaReachesItsCornersAndACircleDoesNot() {
        SparringArena square = new SparringArena(Shape.SQUARE, 6);
        SparringArena circle = new SparringArena(Shape.CIRCLE, 6);
        assertTrue(square.containsBlock(6, 6));
        assertTrue(square.containsBlock(-6, 6));
        assertFalse(circle.containsBlock(6, 6));
        assertTrue(circle.containsBlock(4, 4));
        assertTrue(circle.containsBlock(6, 0));
        assertTrue(circle.containsBlock(0, -6));
    }

    @Test
    void theBlockJustBeyondTheSizeIsOutsideBothShapes() {
        for (Shape shape : Shape.values()) {
            SparringArena arena = new SparringArena(shape, 6);
            assertFalse(arena.containsBlock(7, 0), shape.name());
            assertFalse(arena.containsBlock(0, -7), shape.name());
            assertTrue(arena.containsBlock(0, 0), shape.name());
        }
    }

    @Test
    void aMarginWidensTheArenaForAFighterKnockedOverTheEdge() {
        SparringArena circle = new SparringArena(Shape.CIRCLE, 6);
        assertFalse(circle.contains(9.0D, 0.0D, 0.0D));
        assertTrue(circle.contains(9.0D, 0.0D, SparringRules.RING_LEASH_MARGIN));
        assertFalse(circle.contains(11.0D, 0.0D, SparringRules.RING_LEASH_MARGIN));
    }

    @Test
    void theSizeIsKeptWithinItsLimitsAndCyclesInSteps() {
        assertEquals(SparringArena.MIN_SIZE, new SparringArena(Shape.CIRCLE, 0).size());
        assertEquals(SparringArena.MAX_SIZE, new SparringArena(Shape.SQUARE, 99).size());
        assertFalse(SparringArena.isAllowedSize(SparringArena.MIN_SIZE - 1));
        assertFalse(SparringArena.isAllowedSize(SparringArena.MAX_SIZE + 1));
        SparringArena arena = new SparringArena(Shape.CIRCLE, SparringArena.MIN_SIZE);
        int steps = 0;
        do {
            assertTrue(SparringArena.isAllowedSize(arena.size()));
            arena = new SparringArena(arena.shape(), arena.nextSize());
            steps++;
        } while (arena.size() != SparringArena.MIN_SIZE && steps < 50);
        assertEquals((SparringArena.MAX_SIZE - SparringArena.MIN_SIZE) / SparringArena.SIZE_STEP + 1, steps);
    }

    @Test
    void theFurthestPointOfASquareIsItsCorner() {
        assertEquals(6.5D, new SparringArena(Shape.CIRCLE, 6).furthestPointFromTheCentre(), 1.0e-9);
        assertEquals(6.5D * Math.sqrt(2.0D), new SparringArena(Shape.SQUARE, 6).furthestPointFromTheCentre(), 1.0e-9);
    }

    @Test
    void theCentreMayBeMovedOnlySoFarFromTheBell() {
        assertTrue(SparringArena.mayCentreAt(0, 0, 0));
        assertTrue(SparringArena.mayCentreAt(SparringArena.FURTHEST_CENTRE_FROM_THE_BELL, 0, 0));
        assertTrue(SparringArena.mayCentreAt(-11, -SparringArena.CENTRE_HEIGHT_LIMIT, 11));
        assertFalse(SparringArena.mayCentreAt(SparringArena.FURTHEST_CENTRE_FROM_THE_BELL + 1, 0, 0));
        assertTrue(SparringArena.mayCentreAt(16, 0, 16));
        assertFalse(SparringArena.mayCentreAt(17, 0, 17));
        assertFalse(SparringArena.mayCentreAt(0, SparringArena.CENTRE_HEIGHT_LIMIT + 1, 0));
    }

    @Test
    void spectatorsStandJustOutsideTheArenaAllTheWayRound() {
        for (SparringArena.Shape shape : SparringArena.Shape.values()) {
            for (int size = SparringArena.MIN_SIZE; size <= SparringArena.MAX_SIZE; size += SparringArena.SIZE_STEP) {
                SparringArena arena = new SparringArena(shape, size);
                java.util.Set<SparringArena.Spot> spots = new java.util.HashSet<>();
                for (int index = 0; index < SparringArena.SPECTATOR_SPOTS; index++) {
                    SparringArena.Spot spot = arena.spectatorSpot(index);
                    spots.add(spot);
                    assertFalse(arena.contains(spot.east(), spot.south(), 1.0D), shape + " " + size + " spot " + index + " is clear of the arena");
                    assertTrue(arena.contains(spot.east(), spot.south(), SparringArena.SPECTATORS_STAND_THIS_FAR_OUTSIDE + 0.01D),
                            shape + " " + size + " spot " + index + " is close to the arena");
                }
                assertEquals(SparringArena.SPECTATOR_SPOTS, spots.size());
            }
        }
    }

    @Test
    void anUnknownSavedShapeLoadsAsACircle() {
        assertEquals(Shape.CIRCLE, Shape.byName("HEXAGON"));
        assertEquals(Shape.SQUARE, Shape.byName("SQUARE"));
        assertEquals(Shape.CIRCLE, Shape.byIndex(7));
        assertEquals(Shape.SQUARE, Shape.CIRCLE.next());
        assertEquals(Shape.CIRCLE, Shape.SQUARE.next());
    }
}
