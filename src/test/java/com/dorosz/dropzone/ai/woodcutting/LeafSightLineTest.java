package com.dorosz.dropzone.ai.woodcutting;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class LeafSightLineTest {
    private static LeafSightLine.Obstruction solidAt(int... xyz) {
        Set<String> solid = new HashSet<>();
        for (int i = 0; i < xyz.length; i += 3) {
            solid.add(xyz[i] + "," + xyz[i + 1] + "," + xyz[i + 2]);
        }
        return (x, y, z) -> solid.contains(x + "," + y + "," + z);
    }

    @Test
    void anOpenLineIsClear() {
        assertTrue(LeafSightLine.isClear(0.5, 2.5, 0.5, 6.5, 2.5, 0.5, solidAt()));
    }

    @Test
    void aSolidBlockOnTheLineBlocksIt() {
        assertFalse(LeafSightLine.isClear(0.5, 2.5, 0.5, 6.5, 2.5, 0.5, solidAt(3, 2, 0)));
    }

    @Test
    void aBlockBesideTheLineDoesNotBlockIt() {
        assertTrue(LeafSightLine.isClear(0.5, 2.5, 0.5, 6.5, 2.5, 0.5, solidAt(3, 2, 2, 3, 3, 0, 3, 1, 0)));
    }

    @Test
    void theTargetsOwnBlockNeverBlocksTheLine() {
        assertTrue(LeafSightLine.isClear(0.5, 2.5, 0.5, 6.5, 2.5, 0.5, solidAt(6, 2, 0)));
    }

    @Test
    void anObstructionBeyondTheTargetIsNotReached() {
        assertTrue(LeafSightLine.isClear(0.5, 2.5, 0.5, 6.5, 2.5, 0.5, solidAt(7, 2, 0, 8, 2, 0)));
    }

    @Test
    void aSlopedLineIsCheckedAlongItsWholeLength() {
        assertFalse(LeafSightLine.isClear(0.5, 5.5, 0.5, 8.5, 1.5, 0.5, solidAt(4, 3, 0)));
        assertTrue(LeafSightLine.isClear(0.5, 5.5, 0.5, 8.5, 1.5, 0.5, solidAt(4, 1, 0)));
    }

    @Test
    void aZeroLengthLineIsClear() {
        assertTrue(LeafSightLine.isClear(2.5, 2.5, 2.5, 2.5, 2.5, 2.5, solidAt(2, 2, 2)));
    }
}
