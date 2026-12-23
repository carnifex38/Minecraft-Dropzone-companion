package com.dorosz.dropzone.ai.hazard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DangerZoneTest {
    private static final double FLOOR = 64.0D;
    private static final DangerZone BREATH_ON_THE_GROUND = new DangerZone(0.5D, FLOOR, 0.5D, 3.0D, 0.5D);
    private static final int GROUND = 64;

    @Test
    void aRouteKeepsOneBlockClearOfTheEdge() {
        assertTrue(BREATH_ON_THE_GROUND.reachesCell(0, GROUND, 0), "the middle");
        assertTrue(BREATH_ON_THE_GROUND.reachesCell(3, GROUND, 0), "the edge");
        assertTrue(BREATH_ON_THE_GROUND.reachesCell(4, GROUND, 0), "the block beside the edge, whose middle is exactly one block out");
        assertFalse(BREATH_ON_THE_GROUND.reachesCell(5, GROUND, 0), "two blocks out");
        assertFalse(BREATH_ON_THE_GROUND.reachesCell(-5, GROUND, 0), "two blocks out on the other side");
        assertTrue(BREATH_ON_THE_GROUND.reachesCell(2, GROUND, 2), "a diagonal block inside");
        assertFalse(BREATH_ON_THE_GROUND.reachesCell(3, GROUND, 3), "a diagonal block whose middle is 4.2 blocks out");
    }

    @Test
    void aBodyCountsAsInsideHalfABlockBeforeTheEdge() {
        assertTrue(BREATH_ON_THE_GROUND.reaches(3.9D, FLOOR, 0.5D, DangerZone.STANDING_BODY_HEIGHT, DangerZone.BODY_MARGIN), "0.4 beyond the edge");
        assertFalse(BREATH_ON_THE_GROUND.reaches(4.1D, FLOOR, 0.5D, DangerZone.STANDING_BODY_HEIGHT, DangerZone.BODY_MARGIN), "0.6 beyond the edge");
    }

    @Test
    void onlyABodyThatOverlapsTheZonesHeightIsReached() {
        assertTrue(BREATH_ON_THE_GROUND.reachesCell(0, GROUND, 0), "standing on the same ground");
        assertFalse(BREATH_ON_THE_GROUND.reachesCell(0, GROUND + 1, 0), "standing one block higher, with the feet above the cloud");
        assertTrue(BREATH_ON_THE_GROUND.reachesCell(0, GROUND - 1, 0), "standing one block lower, with the head in the cloud");
        assertFalse(BREATH_ON_THE_GROUND.reachesCell(0, GROUND - 2, 0), "standing two blocks lower, with the head below the cloud");
        assertTrue(BREATH_ON_THE_GROUND.sharesHeightWithCell(GROUND));
        assertFalse(BREATH_ON_THE_GROUND.sharesHeightWithCell(GROUND + 1));
        assertFalse(BREATH_ON_THE_GROUND.sharesHeightWithCell(GROUND - 2));
    }

    @Test
    void distanceIsMeasuredAlongTheGround() {
        assertEquals(25.0D, BREATH_ON_THE_GROUND.horizontalDistanceSqr(3.5D, 4.5D), 1.0E-9D);
    }
}
