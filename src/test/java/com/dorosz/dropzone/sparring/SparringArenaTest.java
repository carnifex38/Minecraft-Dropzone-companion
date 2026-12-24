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

    private static double apart(SparringArena.Spot first, SparringArena.Spot second) {
        return Math.hypot(first.east() - second.east(), first.south() - second.south());
    }

    @Test
    void aCrowdStandsOutsideTheArenaSpacedApartAllTheWayRound() {
        for (SparringArena.Shape shape : SparringArena.Shape.values()) {
            for (int size = SparringArena.MIN_SIZE; size <= SparringArena.MAX_SIZE; size += SparringArena.SIZE_STEP) {
                SparringArena arena = new SparringArena(shape, size);
                for (int spectators : new int[] {1, 2, 5, 8, 13, 24, arena.roomForSpectators()}) {
                    java.util.List<SparringArena.CrowdPlace> places = arena.crowdPlaces(spectators, 0.3D);
                    String where = shape + " " + size + " with " + spectators;
                    assertEquals(spectators, places.size(), where);
                    java.util.List<SparringArena.Spot> spots = new java.util.ArrayList<>();
                    for (SparringArena.CrowdPlace place : places) {
                        SparringArena.Spot spot = arena.spectatorSpot(place.row(), place.alongTheOutline());
                        assertFalse(arena.contains(spot.east(), spot.south(), 1.0D), where + ": a spot is clear of the arena");
                        for (SparringArena.Spot other : spots) {
                            assertTrue(apart(spot, other) >= 1.4D, where + ": two spectators stand " + apart(spot, other) + " apart");
                        }
                        spots.add(spot);
                    }
                }
                assertEquals(arena.roomForSpectators(), arena.crowdPlaces(1000, 0.0D).size(), "a crowd never outgrows its rows");
            }
        }
    }

    @Test
    void theFirstRowFillsBeforeTheSecondAndASmallCrowdIsSpreadEvenly() {
        SparringArena arena = new SparringArena(Shape.CIRCLE, 8);
        java.util.List<SparringArena.CrowdPlace> six = arena.crowdPlaces(6, 0.0D);
        for (int index = 0; index < six.size(); index++) {
            assertEquals(0, six.get(index).row());
            assertEquals(index / 6.0D, six.get(index).alongTheOutline(), 1.0e-9D);
        }
        int firstRow = arena.roomInSpectatorRow(0);
        java.util.List<SparringArena.CrowdPlace> overflow = arena.crowdPlaces(firstRow + 3, 0.0D);
        assertEquals(firstRow, overflow.stream().filter(place -> place.row() == 0).count());
        assertEquals(3, overflow.stream().filter(place -> place.row() == 1).count());
        assertTrue(arena.roomInSpectatorRow(1) > firstRow);
    }

    @Test
    void theOutlineIsMeasuredTheSameWayItIsWalked() {
        for (SparringArena.Shape shape : SparringArena.Shape.values()) {
            SparringArena arena = new SparringArena(shape, 8);
            for (int step = 0; step < 64; step++) {
                double along = step / 64.0D;
                SparringArena.Spot spot = arena.spectatorSpot(0, along);
                assertEquals(along, arena.alongTheOutlineTowards(spot.east(), spot.south()), 1.0e-9D, shape + " at " + along);
            }
            assertEquals(0.0D, arena.alongTheOutlineTowards(5.0D, 0.0D), 1.0e-9D);
            assertEquals(0.25D, arena.alongTheOutlineTowards(0.0D, 5.0D), 1.0e-9D);
            assertEquals(0.5D, arena.alongTheOutlineTowards(-5.0D, 0.0D), 1.0e-9D);
            assertEquals(0.75D, arena.alongTheOutlineTowards(0.0D, -5.0D), 1.0e-9D);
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

    @Test
    void aWalkAcrossTheArenaIsCrossedAndAWalkBesideItIsNot() {
        for (Shape shape : Shape.values()) {
            SparringArena arena = new SparringArena(shape, 6);
            assertTrue(arena.isCrossedByAWalk(-20.0D, 0.0D, 20.0D, 0.0D), shape.name());
            assertTrue(arena.isCrossedByAWalk(-20.0D, 3.0D, 8.0D, 3.0D), shape.name());
            assertFalse(arena.isCrossedByAWalk(-20.0D, 12.0D, 20.0D, 12.0D), shape.name());
            assertFalse(arena.isCrossedByAWalk(20.0D, 0.0D, 8.0D, 0.0D), shape.name());
        }
    }

    @Test
    void aClearWalkGoesStraightToItsSpot() {
        SparringArena arena = new SparringArena(Shape.CIRCLE, 6);
        SparringArena.Spot step = arena.nextStepRoundTheOutside(20.0D, 2.0D, 8.0D, 0.0D);
        assertEquals(8.0D, step.east());
        assertEquals(0.0D, step.south());
    }

    @Test
    void aWalkerOnTheFarSideGoesRoundTheOutsideAndArrives() {
        double walkedPerStep = 0.5D;
        for (Shape shape : Shape.values()) {
            for (int size : new int[] {SparringArena.MIN_SIZE, 8, SparringArena.MAX_SIZE}) {
                SparringArena arena = new SparringArena(shape, size);
                for (double startsAt : new double[] {Math.PI, Math.PI * 0.9D, -Math.PI * 0.75D, Math.PI / 2.0D}) {
                    SparringArena.Spot spot = arena.spectatorSpot(0, 0.0D);
                    double far = arena.furthestPointFromTheCentre() + 10.0D;
                    double east = Math.cos(startsAt) * far;
                    double south = Math.sin(startsAt) * far;
                    String where = shape.name() + " " + size + " from " + startsAt;
                    boolean arrived = false;
                    for (int step = 0; step < 2000 && !arrived; step++) {
                        SparringArena.Spot next = arena.nextStepRoundTheOutside(east, south, spot.east(), spot.south());
                        double length = Math.hypot(next.east() - east, next.south() - south);
                        if (length <= walkedPerStep) {
                            east = next.east();
                            south = next.south();
                        } else {
                            east += (next.east() - east) / length * walkedPerStep;
                            south += (next.south() - south) / length * walkedPerStep;
                        }
                        assertFalse(arena.contains(east, south, 0.0D), where + " walked into the arena at " + east + ", " + south);
                        arrived = east == spot.east() && south == spot.south();
                    }
                    assertTrue(arrived, where + " never arrived");
                }
            }
        }
    }

    @Test
    void aWalkerCaughtInsideTheArenaLeavesItTheShortWay() {
        SparringArena arena = new SparringArena(Shape.CIRCLE, 6);
        SparringArena.Spot step = arena.nextStepRoundTheOutside(-3.0D, 0.0D, 8.0D, 0.0D);
        assertTrue(step.east() < -arena.edge());
        assertEquals(0.0D, step.south(), 1.0E-9D);
    }
}
