package com.dorosz.dropzone.compat.bettercombat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SwingArcTest {

    private static final float TOLERANCE = 1.0E-4F;
    private static final double HUSK_HALF_WIDTH = 0.3D;

    @Test
    void aSidewaysSlashCoversHalfItsArcToEachSide() {
        assertEquals(60.0D, SwingArc.halfAngleDegrees(true, 120.0D), TOLERANCE);
        assertEquals(180.0D, SwingArc.halfAngleDegrees(true, 720.0D), TOLERANCE);
    }

    @Test
    void stabsAndOverheadSwingsStayNarrow() {
        assertEquals(SwingArc.NARROW_HALF_ANGLE_DEGREES, SwingArc.halfAngleDegrees(false, 120.0D), TOLERANCE);
        assertEquals(SwingArc.NARROW_HALF_ANGLE_DEGREES, SwingArc.halfAngleDegrees(true, 0.0D), TOLERANCE);
        assertEquals(SwingArc.NARROW_HALF_ANGLE_DEGREES, SwingArc.halfAngleDegrees(true, 10.0D), TOLERANCE);
    }

    @Test
    void theArcCoversWhatStandsInsideItsAngle() {
        assertTrue(SwingArc.covers(1.0D, 0.0D, 2.0D, 0.0D, HUSK_HALF_WIDTH, 20.0D));
        assertTrue(SwingArc.covers(1.0D, 0.0D, 2.0D, 1.5D, HUSK_HALF_WIDTH, 60.0D));
        assertTrue(SwingArc.covers(1.0D, 0.0D, 2.0D, -1.5D, HUSK_HALF_WIDTH, 60.0D));
    }

    @Test
    void theArcMissesWhatStandsBesideOrBehindIt() {
        assertFalse(SwingArc.covers(1.0D, 0.0D, 2.0D, 1.5D, HUSK_HALF_WIDTH, 20.0D));
        assertFalse(SwingArc.covers(1.0D, 0.0D, -2.0D, 0.0D, HUSK_HALF_WIDTH, 60.0D));
        assertFalse(SwingArc.covers(1.0D, 0.0D, 0.0D, 2.0D, HUSK_HALF_WIDTH, 60.0D));
    }

    @Test
    void aWideBodyIsCaughtByItsNearEdge() {
        assertFalse(SwingArc.covers(1.0D, 0.0D, 2.0D, 1.0D, 0.0D, 20.0D));
        assertTrue(SwingArc.covers(1.0D, 0.0D, 2.0D, 1.0D, 0.5D, 20.0D));
    }

    @Test
    void aTargetOnTopOfTheAttackerIsAlwaysCovered() {
        assertTrue(SwingArc.covers(1.0D, 0.0D, -0.1D, 0.0D, HUSK_HALF_WIDTH, 20.0D));
    }

    @Test
    void aFullCircleOrAMissingAimCoversEveryDirection() {
        assertTrue(SwingArc.covers(1.0D, 0.0D, -2.0D, 0.0D, HUSK_HALF_WIDTH, 180.0D));
        assertTrue(SwingArc.covers(0.0D, 0.0D, -2.0D, 0.0D, HUSK_HALF_WIDTH, 20.0D));
    }

    @Test
    void aSidewaysSlashReachesOnlyTargetsNearTheAttackersHeight() {
        assertTrue(SwingArc.sidewaysSlashReachesHeight(64.0D, 65.62D, 64.0D, 65.95D));
        assertTrue(SwingArc.sidewaysSlashReachesHeight(64.0D, 65.62D, 62.5D, 63.2D));
        assertFalse(SwingArc.sidewaysSlashReachesHeight(64.0D, 65.62D, 60.0D, 61.95D));
        assertFalse(SwingArc.sidewaysSlashReachesHeight(64.0D, 65.62D, 67.0D, 68.95D));
    }

    @Test
    void aSwingAtOneTargetKeepsItsFullDamage() {
        assertEquals(1.0F, SwingArc.damageShare(1, 4, 0.5F, 0.0D), TOLERANCE);
        assertEquals(1.0F, SwingArc.damageShare(0, 4, 0.5F, 0.0D), TOLERANCE);
    }

    @Test
    void eachExtraTargetWeakensTheSwingUpToTheFullPenalty() {
        assertEquals(0.875F, SwingArc.damageShare(2, 4, 0.5F, 0.0D), TOLERANCE);
        assertEquals(0.75F, SwingArc.damageShare(3, 4, 0.5F, 0.0D), TOLERANCE);
        assertEquals(0.5F, SwingArc.damageShare(5, 4, 0.5F, 0.0D), TOLERANCE);
        assertEquals(0.5F, SwingArc.damageShare(9, 4, 0.5F, 0.0D), TOLERANCE);
    }

    @Test
    void sweepingSkillForgivesItsShareOfThePenalty() {
        assertEquals(0.875F, SwingArc.damageShare(5, 4, 0.5F, 0.75D), TOLERANCE);
        assertEquals(1.0F, SwingArc.damageShare(5, 4, 0.5F, 1.0D), TOLERANCE);
        assertEquals(1.0F, SwingArc.damageShare(5, 4, 0.5F, 3.0D), TOLERANCE);
    }

    @Test
    void oddPenaltySettingsNeverTurnDamageNegativeOrAboveFull() {
        assertEquals(1.0F, SwingArc.damageShare(3, 4, 0.0F, 0.0D), TOLERANCE);
        assertEquals(1.0F, SwingArc.damageShare(3, 4, -0.5F, 0.0D), TOLERANCE);
        assertEquals(0.0F, SwingArc.damageShare(3, 0, 2.0F, 0.0D), TOLERANCE);
        assertEquals(0.5F, SwingArc.damageShare(2, 0, 0.5F, 0.0D), TOLERANCE);
    }
}
