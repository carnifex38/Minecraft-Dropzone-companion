package com.dorosz.dropzone.ai.pathfinding;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StraightLaneTest {
    private static final int SAMPLES_ACROSS_A_BLOCK = 20;
    private static final double WELL_INSIDE = 0.01D;
    private static final double JUST_OUTSIDE = 0.05D;
    private static final int RANDOM_LANES = 400;

    private record Column(int x, int z) {}

    private static Set<Column> columnsOf(double fromX, double fromZ, double toX, double toZ) {
        Set<Column> columns = new LinkedHashSet<>();
        assertTrue(StraightLane.everyColumnPasses(fromX, fromZ, toX, toZ, (x, z) -> columns.add(new Column(x, z))),
                "a block was reported twice");
        return columns;
    }

    private static Set<Column> columnsOf(double fromX, double fromZ, double toX, double toZ, double halfWidth) {
        Set<Column> columns = new LinkedHashSet<>();
        assertTrue(StraightLane.everyColumnPasses(fromX, fromZ, toX, toZ, halfWidth, (x, z) -> columns.add(new Column(x, z))),
                "a block was reported twice");
        return columns;
    }

    private static boolean hasASampleInTheLane(Column column, double fromX, double fromZ, double toX, double toZ, double margin) {
        double runX = toX - fromX;
        double runZ = toZ - fromZ;
        double length = Math.sqrt(runX * runX + runZ * runZ);
        double alongX = runX / length;
        double alongZ = runZ / length;
        for (int sampleX = 0; sampleX < SAMPLES_ACROSS_A_BLOCK; sampleX++) {
            for (int sampleZ = 0; sampleZ < SAMPLES_ACROSS_A_BLOCK; sampleZ++) {
                double pointX = column.x() + (sampleX + 0.5D) / SAMPLES_ACROSS_A_BLOCK - fromX;
                double pointZ = column.z() + (sampleZ + 0.5D) / SAMPLES_ACROSS_A_BLOCK - fromZ;
                double along = pointX * alongX + pointZ * alongZ;
                double across = pointZ * alongX - pointX * alongZ;
                if (along >= -margin && along <= length + margin && Math.abs(across) <= StraightLane.HALF_WIDTH + margin) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void aLaneAlongARowThroughItsCentresTouchesThatRowOnly() {
        Set<Column> alongX = columnsOf(2.5D, 7.5D, 9.5D, 7.5D);
        Set<Column> alongZ = columnsOf(-3.5D, 4.5D, -3.5D, -2.5D);

        Set<Column> expectedAlongX = new LinkedHashSet<>();
        for (int x = 2; x <= 9; x++) {
            expectedAlongX.add(new Column(x, 7));
        }
        Set<Column> expectedAlongZ = new LinkedHashSet<>();
        for (int z = 4; z >= -3; z--) {
            expectedAlongZ.add(new Column(-4, z));
        }
        assertEquals(expectedAlongX, alongX);
        assertEquals(expectedAlongZ, alongZ);
    }

    @Test
    void aLaneAHairOffTheCentreOfARowTouchesThatRowOnly() {
        Set<Column> columns = columnsOf(2.5D, 7.500001D, 5.5D, 7.500001D);

        Set<Column> expected = new LinkedHashSet<>();
        for (int x = 2; x <= 5; x++) {
            expected.add(new Column(x, 7));
        }
        assertEquals(expected, columns);
    }

    @Test
    void aLaneATenthOfABlockOffTheCentreOfARowTouchesTheRowBesideItToo() {
        Set<Column> columns = columnsOf(2.5D, 7.6D, 5.5D, 7.6D);

        Set<Column> expected = new LinkedHashSet<>();
        for (int x = 2; x <= 5; x++) {
            expected.add(new Column(x, 7));
            expected.add(new Column(x, 8));
        }
        assertEquals(expected, columns);
    }

    @Test
    void aNarrowerLaneTouchesTheRowBesideItOnlyOnceItsOwnWidthReachesThatRow() {
        double halfABody = 0.3D;
        Set<Column> reachingTheEdgeOfItsRow = columnsOf(2.5D, 7.3D, 5.5D, 7.3D, halfABody);
        Set<Column> overTheEdgeOfItsRow = columnsOf(2.5D, 7.25D, 5.5D, 7.25D, halfABody);

        Set<Column> itsRowOnly = new LinkedHashSet<>();
        Set<Column> itsRowAndTheRowBeside = new LinkedHashSet<>();
        for (int x = 2; x <= 5; x++) {
            itsRowOnly.add(new Column(x, 7));
            itsRowAndTheRowBeside.add(new Column(x, 6));
            itsRowAndTheRowBeside.add(new Column(x, 7));
        }
        assertEquals(itsRowOnly, reachingTheEdgeOfItsRow);
        assertEquals(itsRowAndTheRowBeside, overTheEdgeOfItsRow);
    }

    @Test
    void aDiagonalLaneTouchesTheBlocksItsCornersCut() {
        Set<Column> columns = columnsOf(0.5D, 0.5D, 4.5D, 4.5D);

        Set<Column> expected = new LinkedHashSet<>();
        for (int step = 0; step <= 4; step++) {
            expected.add(new Column(step, step));
            if (step < 4) {
                expected.add(new Column(step + 1, step));
                expected.add(new Column(step, step + 1));
            }
        }
        assertEquals(expected, columns);
    }

    @Test
    void aLaneTouchesTheBlocksItsWidthSweepsAndNoOthers() {
        Random random = new Random(20261222L);
        for (int lane = 0; lane < RANDOM_LANES; lane++) {
            double fromX = random.nextDouble() * 20.0D - 10.0D;
            double fromZ = random.nextDouble() * 20.0D - 10.0D;
            double toX = fromX + random.nextDouble() * 30.0D - 15.0D;
            double toZ = fromZ + random.nextDouble() * 30.0D - 15.0D;
            if (Math.hypot(toX - fromX, toZ - fromZ) < 0.5D) {
                continue;
            }
            Set<Column> columns = columnsOf(fromX, fromZ, toX, toZ);
            String described = "lane " + fromX + "," + fromZ + " to " + toX + "," + toZ;
            int lowX = (int) Math.floor(Math.min(fromX, toX)) - 2;
            int highX = (int) Math.floor(Math.max(fromX, toX)) + 2;
            int lowZ = (int) Math.floor(Math.min(fromZ, toZ)) - 2;
            int highZ = (int) Math.floor(Math.max(fromZ, toZ)) + 2;
            for (int x = lowX; x <= highX; x++) {
                for (int z = lowZ; z <= highZ; z++) {
                    Column column = new Column(x, z);
                    if (hasASampleInTheLane(column, fromX, fromZ, toX, toZ, -WELL_INSIDE)) {
                        assertTrue(columns.contains(column), described + " misses block " + column);
                    }
                    if (columns.contains(column)) {
                        assertTrue(hasASampleInTheLane(column, fromX, fromZ, toX, toZ, JUST_OUTSIDE),
                                described + " reports block " + column + " that it does not touch");
                    }
                }
            }
        }
    }

    @Test
    void aLaneOfNoLengthIsTheBlockItStartsIn() {
        assertEquals(Set.of(new Column(-2, 6)), columnsOf(-1.7D, 6.2D, -1.7D, 6.2D));
    }

    @Test
    void aLaneAsksAboutTheBlockItStartsInFirstAndStopsAtTheFirstBlockThatFails() {
        List<Column> asked = new ArrayList<>();

        boolean passed = StraightLane.everyColumnPasses(3.5D, 3.5D, 12.5D, 3.5D, (x, z) -> {
            asked.add(new Column(x, z));
            return x < 6;
        });

        assertFalse(passed);
        assertEquals(List.of(new Column(3, 3), new Column(4, 3), new Column(5, 3), new Column(6, 3)), asked);
    }
}
