package com.dorosz.dropzone.compat.epicfight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dorosz.dropzone.compat.epicfight.SpecialMoveRules.ChargeStep;
import com.dorosz.dropzone.compat.epicfight.SpecialMoveRules.Situation;
import com.dorosz.dropzone.compat.epicfight.SpecialMoveRules.Timing;
import org.junit.jupiter.api.Test;

class SpecialMoveRulesTest {
    private static final double REACH = 2.0D;
    private static final double CLOSING = 0.1D;
    private static final double STANDING = 0.0D;
    private static final double NO_ENEMY = Double.MAX_VALUE;
    private static final double TOLERANCE = 1.0E-9D;
    private static final int LONG = SpecialMoveRules.SHORTEST_CHARGE_TICKS;
    private static final int QUICK = SpecialMoveRules.TICKS_A_QUICK_CHARGE_IS_HELD;

    private static Situation enemy(double blocks, double closing, boolean reeling, int insideTheSweep) {
        return new Situation(blocks, closing, reeling, insideTheSweep, blocks <= REACH ? Math.max(1, insideTheSweep) : 0);
    }

    private static Situation enemyOnItsWayWithAnotherWithinReach(double blocks) {
        return new Situation(blocks, CLOSING, false, 0, 1);
    }

    @Test
    void aSpecialMoveIsEarnedByFiveLandedHitsAndEightSecondsTogether() {
        assertTrue(SpecialMoveRules.isEarned(5, 160L));
        assertTrue(SpecialMoveRules.isEarned(9, 4000L));
        assertFalse(SpecialMoveRules.isEarned(4, 4000L));
        assertFalse(SpecialMoveRules.isEarned(5, 159L));
        assertFalse(SpecialMoveRules.isEarned(0, 0L));
    }

    @Test
    void aQuickMoveNeedsAnEnemyThatIsReelingOrTwoEnemiesInsideItsSweep() {
        assertTrue(SpecialMoveRules.mayBegin(Timing.QUICK, REACH, enemy(1.5D, STANDING, true, 1)));
        assertTrue(SpecialMoveRules.mayBegin(Timing.QUICK, REACH, enemy(1.5D, STANDING, false, 2)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.QUICK, REACH, enemy(1.5D, STANDING, false, 1)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.QUICK, REACH, enemy(1.5D, CLOSING, false, 1)));
    }

    @Test
    void aQuickMoveNeverBeginsFromBeyondItsReach() {
        assertFalse(SpecialMoveRules.mayBegin(Timing.QUICK, REACH, enemy(2.1D, CLOSING, true, 1)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.QUICK, REACH, enemy(2.1D, CLOSING, false, 3)));
        assertEquals(REACH, SpecialMoveRules.furthestItMayBeginFrom(Timing.QUICK, REACH), TOLERANCE);
    }

    @Test
    void aSlowMoveBeginsWhileAClosingEnemyIsStillJustOutOfReach() {
        assertTrue(SpecialMoveRules.mayBegin(Timing.SLOW, REACH, enemy(3.0D, CLOSING, false, 0)));
        assertTrue(SpecialMoveRules.mayBegin(Timing.SLOW, REACH, enemy(3.5D, CLOSING, false, 0)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.SLOW, REACH, enemy(3.6D, CLOSING, false, 0)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.SLOW, REACH, enemy(3.0D, STANDING, false, 0)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.SLOW, REACH, enemy(3.0D, -CLOSING, false, 0)));
        assertEquals(3.5D, SpecialMoveRules.furthestItMayBeginFrom(Timing.SLOW, REACH), TOLERANCE);
    }

    @Test
    void aSlowMoveIsNeverStartedWithAnEnemyAlreadyWithinReach() {
        assertFalse(SpecialMoveRules.mayBegin(Timing.SLOW, REACH, enemy(1.5D, CLOSING, false, 1)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.SLOW, REACH, enemy(1.5D, STANDING, false, 3)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.SLOW, REACH, enemy(1.5D, STANDING, true, 1)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.SLOW, REACH, enemyOnItsWayWithAnotherWithinReach(3.0D)));
    }

    @Test
    void aSecondStrikeFollowsOnlyAFirstStrikeThatLandedOnACreatureStillAliveAndABodyThatIsFree() {
        assertTrue(SpecialMoveRules.followsWithItsSecondStrike(true, true));
        assertFalse(SpecialMoveRules.followsWithItsSecondStrike(false, true));
        assertFalse(SpecialMoveRules.followsWithItsSecondStrike(true, false));
        assertFalse(SpecialMoveRules.followsWithItsSecondStrike(false, false));
    }

    @Test
    void theStrikesOfAMoveThatHasSeveralTakeTurnsFromOneUseToTheNext() {
        assertEquals(0, SpecialMoveRules.turnAmong(2, 0));
        assertEquals(1, SpecialMoveRules.turnAmong(2, 1));
        assertEquals(0, SpecialMoveRules.turnAmong(2, 2));
        assertEquals(0, SpecialMoveRules.turnAmong(1, 0));
        assertEquals(0, SpecialMoveRules.turnAmong(1, 7));
        assertEquals(1, SpecialMoveRules.turnAmong(2, Integer.MAX_VALUE));
        assertEquals(0, SpecialMoveRules.turnAmong(2, Integer.MIN_VALUE));
    }

    @Test
    void theComboGoesOnOnlyAfterAMoveThatLetsItAndOnceTheBodyMayBeginABasicAttack() {
        assertTrue(SpecialMoveRules.mayGoOnWithItsCombo(true, true));
        assertFalse(SpecialMoveRules.mayGoOnWithItsCombo(true, false));
        assertFalse(SpecialMoveRules.mayGoOnWithItsCombo(false, true));
    }

    @Test
    void aChargeBeginsWhileAClosingEnemyIsFourToSevenBlocksAway() {
        assertTrue(SpecialMoveRules.mayBegin(Timing.CHARGED, REACH, enemy(4.0D, CLOSING, false, 0)));
        assertTrue(SpecialMoveRules.mayBegin(Timing.CHARGED, REACH, enemy(7.0D, CLOSING, false, 0)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.CHARGED, REACH, enemy(3.9D, CLOSING, false, 0)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.CHARGED, REACH, enemy(7.1D, CLOSING, false, 0)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.CHARGED, REACH, enemy(5.0D, STANDING, false, 0)));
        assertEquals(7.0D, SpecialMoveRules.furthestItMayBeginFrom(Timing.CHARGED, REACH), TOLERANCE);
    }

    @Test
    void aLongChargeIsNeverBegunWithAnEnemyAlreadyWithinReach() {
        assertFalse(SpecialMoveRules.mayBegin(Timing.CHARGED, REACH, enemy(1.5D, STANDING, true, 1)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.CHARGED, REACH, enemy(1.5D, CLOSING, false, 2)));
        assertFalse(SpecialMoveRules.mayBegin(Timing.CHARGED, REACH, enemyOnItsWayWithAnotherWithinReach(5.0D)));
    }

    @Test
    void aQuickChargeBeginsWhereAQuickMoveWould() {
        assertTrue(SpecialMoveRules.mayBeginAQuickCharge(REACH, enemy(1.5D, STANDING, true, 1)));
        assertTrue(SpecialMoveRules.mayBeginAQuickCharge(REACH, enemy(1.5D, CLOSING, false, 2)));
        assertFalse(SpecialMoveRules.mayBeginAQuickCharge(REACH, enemy(1.5D, STANDING, false, 1)));
        assertFalse(SpecialMoveRules.mayBeginAQuickCharge(REACH, enemy(2.1D, CLOSING, true, 1)));
        assertFalse(SpecialMoveRules.mayBeginAQuickCharge(REACH, enemy(5.0D, CLOSING, false, 0)));
    }

    @Test
    void aQuickChargeMayBeginHalfABlockBeyondTheReachOfItsMove() {
        double reach = SpecialMoveRules.reachAQuickChargeBeginsWithin(REACH);
        assertEquals(REACH + 0.5D, reach, 1.0E-9D);
        assertTrue(SpecialMoveRules.mayBeginAQuickCharge(reach, enemy(REACH + 0.4D, STANDING, true, 1)));
        assertTrue(SpecialMoveRules.mayBeginAQuickCharge(reach, enemy(REACH + 0.4D, CLOSING, false, 2)));
        assertFalse(SpecialMoveRules.mayBeginAQuickCharge(reach, enemy(REACH + 0.6D, CLOSING, true, 2)));
    }

    @Test
    void aChargeIsHeldUntilItIsLongEnoughAndAnEnemyIsWithinReachOfTheStrike() {
        assertEquals(ChargeStep.HOLD, SpecialMoveRules.nextChargeStep(5, LONG, true, false, 1.0D, REACH));
        assertEquals(ChargeStep.RELEASE, SpecialMoveRules.nextChargeStep(6, LONG, true, false, 1.0D, REACH));
        assertEquals(ChargeStep.HOLD, SpecialMoveRules.nextChargeStep(20, LONG, true, false, 2.5D, REACH));
        assertEquals(ChargeStep.RELEASE, SpecialMoveRules.nextChargeStep(20, LONG, true, false, 2.0D, REACH));
        assertEquals(ChargeStep.HOLD, SpecialMoveRules.nextChargeStep(59, LONG, true, false, 5.0D, REACH));
    }

    @Test
    void aQuickChargeIsLetGoAsSoonAsItHasLastedItsFewTicksWithAnEnemyStillWithinReach() {
        assertEquals(ChargeStep.HOLD, SpecialMoveRules.nextChargeStep(QUICK - 1, QUICK, true, false, 1.5D, REACH));
        assertEquals(ChargeStep.RELEASE, SpecialMoveRules.nextChargeStep(QUICK, QUICK, true, false, 1.5D, REACH));
        assertEquals(ChargeStep.HOLD, SpecialMoveRules.nextChargeStep(QUICK, QUICK, true, false, 2.6D, REACH));
        assertEquals(ChargeStep.RELEASE, SpecialMoveRules.nextChargeStep(QUICK + 9, QUICK, true, false, 2.0D, REACH));
        assertEquals(ChargeStep.INTERRUPTED, SpecialMoveRules.nextChargeStep(QUICK, QUICK, true, true, 1.5D, REACH));
    }

    @Test
    void aChargeIsNotHeldLongerThanItsDashMayUse() {
        assertEquals(QUICK, SpecialMoveRules.ticksAChargeIsWorthHolding(QUICK, SpecialMoveRules.FULL_CHARGE_TICKS));
        assertEquals(10, SpecialMoveRules.ticksAChargeIsWorthHolding(15, 10));
        assertEquals(LONG, SpecialMoveRules.ticksAChargeIsWorthHolding(15, 5));
        assertEquals(LONG, SpecialMoveRules.ticksAChargeIsWorthHolding(15, 0));
        assertEquals(LONG, SpecialMoveRules.ticksAChargeIsWorthHolding(LONG, SpecialMoveRules.FULL_CHARGE_TICKS));
    }

    @Test
    void aChargeIsInterruptedWhenTheCompanionIsHitOrItsBodyStopsCharging() {
        assertEquals(ChargeStep.INTERRUPTED, SpecialMoveRules.nextChargeStep(10, LONG, true, true, 1.0D, REACH));
        assertEquals(ChargeStep.INTERRUPTED, SpecialMoveRules.nextChargeStep(10, LONG, false, false, 1.0D, REACH));
        assertEquals(ChargeStep.INTERRUPTED, SpecialMoveRules.nextChargeStep(60, LONG, true, true, 5.0D, REACH));
        assertEquals(ChargeStep.INTERRUPTED, SpecialMoveRules.nextChargeStep(10, LONG, false, false, NO_ENEMY, REACH));
    }

    @Test
    void aChargeIsGivenUpWhenNoEnemyComes() {
        assertEquals(ChargeStep.GIVEN_UP, SpecialMoveRules.nextChargeStep(10, LONG, true, false, NO_ENEMY, REACH));
        assertEquals(ChargeStep.GIVEN_UP, SpecialMoveRules.nextChargeStep(10, LONG, true, false, 10.1D, REACH));
        assertEquals(ChargeStep.GIVEN_UP, SpecialMoveRules.nextChargeStep(60, LONG, true, false, 5.0D, REACH));
        assertEquals(ChargeStep.RELEASE, SpecialMoveRules.nextChargeStep(60, LONG, true, false, 2.0D, REACH));
    }

    @Test
    void anInterruptedChargeMayBeTriedAgainAfterTwoSeconds() {
        assertFalse(SpecialMoveRules.mayTryAgainAfterAnInterruptedCharge(0L));
        assertFalse(SpecialMoveRules.mayTryAgainAfterAnInterruptedCharge(39L));
        assertTrue(SpecialMoveRules.mayTryAgainAfterAnInterruptedCharge(40L));
        assertTrue(SpecialMoveRules.mayTryAgainAfterAnInterruptedCharge(4000L));
        assertTrue(SpecialMoveRules.TICKS_BEFORE_ANOTHER_TRY_AFTER_AN_INTERRUPTED_CHARGE < SpecialMoveRules.TICKS_BETWEEN_SPECIAL_MOVES);
    }

    @Test
    void aChargeGainsNoPowerPastFullAndSlowsTheCompanionByUpToFourFifths() {
        assertEquals(0, SpecialMoveRules.powerOf(-3));
        assertEquals(12, SpecialMoveRules.powerOf(12));
        assertEquals(30, SpecialMoveRules.powerOf(30));
        assertEquals(30, SpecialMoveRules.powerOf(55));
        assertEquals(0.0D, SpecialMoveRules.slowDownAfter(0), TOLERANCE);
        assertEquals(0.4D, SpecialMoveRules.slowDownAfter(15), TOLERANCE);
        assertEquals(0.8D, SpecialMoveRules.slowDownAfter(30), TOLERANCE);
        assertEquals(0.8D, SpecialMoveRules.slowDownAfter(60), TOLERANCE);
    }

    @Test
    void anEnemyIsInsideASweepWhenItStandsWithinSixtyDegreesOfTheAim() {
        assertTrue(SpecialMoveRules.isInsideASweepTowards(0.0D, 2.0D, 0.0D, 1.0D));
        assertTrue(SpecialMoveRules.isInsideASweepTowards(0.0D, 2.0D, 1.0D, 1.0D));
        assertTrue(SpecialMoveRules.isInsideASweepTowards(0.0D, 2.0D, Math.sin(Math.toRadians(60.0D)), Math.cos(Math.toRadians(60.0D))));
        assertFalse(SpecialMoveRules.isInsideASweepTowards(0.0D, 2.0D, 1.0D, 0.0D));
        assertFalse(SpecialMoveRules.isInsideASweepTowards(0.0D, 2.0D, 0.0D, -1.0D));
        assertTrue(SpecialMoveRules.isInsideASweepTowards(0.0D, 2.0D, 0.0D, 0.0D));
    }

    @Test
    void aStrikeThatDashesCountsThreeQuartersOfItsDashAsReach() {
        assertEquals(2.0D, SpecialMoveRules.reachOfAChargedStrike(2.0D, 0.0D), TOLERANCE);
        assertEquals(5.0D, SpecialMoveRules.reachOfAChargedStrike(2.0D, 4.0D), TOLERANCE);
        assertEquals(2.0D, SpecialMoveRules.reachOfAChargedStrike(2.0D, -1.0D), TOLERANCE);
    }

    @Test
    void theDashOfAStretchedStrikeGrowsWithTheStretch() {
        assertEquals(2.137D, SpecialMoveRules.blocksAStretchedDashTravels(-0.388D, -2.006D, -3.064D, 0.6666D), 0.001D);
        assertEquals(2.676D, SpecialMoveRules.blocksAStretchedDashTravels(-0.388D, -2.006D, -3.064D, 1.0D), 0.001D);
        assertEquals(11.845D, SpecialMoveRules.blocksAStretchedDashTravels(-0.388D, -2.006D, -3.064D, 6.6666D), 0.001D);
        assertEquals(0.0D, SpecialMoveRules.blocksAStretchedDashTravels(0.0D, 0.0D, 0.0D, 6.6666D), TOLERANCE);
    }

    @Test
    void aStrikeCarriesItsUserAsFarAsItsFurthestKeyframeFromTheFirst() {
        assertEquals(2.23D, SpecialMoveRules.furthestAStrikeCarriesItsUser(new double[] {0.0D, -0.4D, -2.23D, -2.1D}), TOLERANCE);
        assertEquals(1.5D, SpecialMoveRules.furthestAStrikeCarriesItsUser(new double[] {-0.5D, -2.0D, -1.0D}), TOLERANCE);
        assertEquals(0.0D, SpecialMoveRules.furthestAStrikeCarriesItsUser(new double[] {-0.3D}), TOLERANCE);
        assertEquals(0.0D, SpecialMoveRules.furthestAStrikeCarriesItsUser(new double[0]), TOLERANCE);
    }

    @Test
    void aReleasedChargeKeepsOnlyThePowerWhoseDashStaysWithinTheBlocksAllowed() {
        assertEquals(20, SpecialMoveRules.powerThatKeepsADashWithin(20, power -> 0.0D, 4.0D));
        assertEquals(30, SpecialMoveRules.powerThatKeepsADashWithin(45, power -> 0.0D, 4.0D));
        assertEquals(5, SpecialMoveRules.powerThatKeepsADashWithin(20, power -> 2.0D + 0.4D * power, 4.0D));
        assertEquals(12, SpecialMoveRules.powerThatKeepsADashWithin(12, power -> 2.0D + 0.4D * power, 9.0D));
        assertEquals(0, SpecialMoveRules.powerThatKeepsADashWithin(20, power -> 2.0D + 0.4D * power, 1.0D));
    }
}
