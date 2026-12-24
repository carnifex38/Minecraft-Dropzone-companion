package com.dorosz.dropzone.compat.epicfight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dorosz.dropzone.compat.epicfight.DefenceRules.Blow;
import com.dorosz.dropzone.compat.epicfight.DefenceRules.DodgeBill;
import com.dorosz.dropzone.compat.epicfight.DefenceRules.Kind;
import com.dorosz.dropzone.compat.epicfight.DefenceRules.Response;
import com.dorosz.dropzone.compat.epicfight.DefenceRules.Side;
import com.dorosz.dropzone.compat.epicfight.DefenceRules.Standing;
import com.dorosz.dropzone.entity.DodgeStyle;
import com.dorosz.dropzone.entity.GuardStyle;
import java.util.List;
import org.junit.jupiter.api.Test;

class DefenceRulesTest {
    private static final float TOLERANCE = 1.0E-4F;
    private static final float FULL = CompanionStamina.MOST;
    private static final boolean FROM_THE_FRONT = true;
    private static final boolean FROM_BEHIND = false;
    private static final double HALF_WIDTH = 0.3D;
    private static final double HEIGHT = 1.8D;
    private static final long LONG_AGO = 100000L;
    private static final boolean GUARD_UP = true;
    private static final boolean GUARD_DOWN = false;

    private static Blow blow(int ticks, boolean fromTheFront) {
        return new Blow(ticks, fromTheFront, Kind.STRIKE, DefenceRules.IMPACT_OF_A_PLAIN_BLOW);
    }

    private static Blow heavyBlow(int ticks, float impact) {
        return new Blow(ticks, FROM_THE_FRONT, Kind.STRIKE, impact);
    }

    private static Blow shot(int ticks) {
        return new Blow(ticks, true, Kind.SHOT, DefenceRules.IMPACT_OF_A_PLAIN_BLOW);
    }

    private static Blow blast(int ticks, float damage) {
        return new Blow(ticks, FROM_THE_FRONT, Kind.BLAST, damage);
    }

    private static Standing standing(DodgeStyle dodge, GuardStyle guard, float stamina) {
        return standing(dodge, guard, true, false, stamina, 0, true);
    }

    private static Standing standing(
            DodgeStyle dodge,
            GuardStyle guard,
            boolean holdsSomethingToGuardWith,
            boolean guardIsWornOut,
            float stamina,
            int blocksInARow,
            boolean freeForANewMove) {
        return new Standing(
                dodge, guard, holdsSomethingToGuardWith, false, guardIsWornOut, stamina, blocksInARow, GUARD_DOWN, LONG_AGO, freeForANewMove, false, 0.0F, false);
    }

    private static Standing withTheWeaponOfItsGuard(DodgeStyle dodge, GuardStyle guard, float stamina, int blocksInARow) {
        return new Standing(dodge, guard, true, true, false, stamina, blocksInARow, GUARD_DOWN, LONG_AGO, true, false, 0.0F, false);
    }

    private static boolean holdsItsSwingBackInADuel(Blow blow, Standing standing) {
        return DefenceRules.holdsTheNextSwingBackForAParry(blow, standing, 1);
    }

    private static Standing parrying(boolean guardIsUp, long ticksSinceTheLastParry, float stamina) {
        return new Standing(
                DodgeStyle.NONE, GuardStyle.PARRYING, true, true, false, stamina, 0, guardIsUp, ticksSinceTheLastParry, true, false, 0.0F, false);
    }

    private static Standing stepping(float stamina, float healthADodgeMaySpend, boolean aDodgeIsFreeOnce) {
        return new Standing(
                DodgeStyle.STEP, GuardStyle.NONE, false, false, false, stamina, 0, GUARD_DOWN, LONG_AGO, true, false, healthADodgeMaySpend, aDodgeIsFreeOnce);
    }

    private static Standing heldByAMove(boolean mayDodgeOutOfWhatHoldsIt) {
        return new Standing(
                DodgeStyle.STEP, GuardStyle.GUARD, true, false, false, FULL, 0, GUARD_DOWN, LONG_AGO, false, mayDodgeOutOfWhatHoldsIt, 0.0F, false);
    }

    @Test
    void aStepCostsThreeAndARollFour() {
        assertEquals(3.0F, DefenceRules.staminaADodgeCosts(DodgeStyle.STEP), TOLERANCE);
        assertEquals(4.0F, DefenceRules.staminaADodgeCosts(DodgeStyle.ROLL), TOLERANCE);
        assertEquals(0.0F, DefenceRules.staminaADodgeCosts(DodgeStyle.NONE), TOLERANCE);
    }

    @Test
    void eachBlockInARowCostsMoreThanTheOneBefore() {
        assertEquals(0.3F, DefenceRules.staminaABlockCosts(1, DefenceRules.IMPACT_OF_A_PLAIN_BLOW), TOLERANCE);
        assertEquals(0.6F, DefenceRules.staminaABlockCosts(2, DefenceRules.IMPACT_OF_A_PLAIN_BLOW), TOLERANCE);
        assertEquals(0.9F, DefenceRules.staminaABlockCosts(3, DefenceRules.IMPACT_OF_A_PLAIN_BLOW), TOLERANCE);
    }

    @Test
    void aHeavierBlowCostsMoreToBlock() {
        assertEquals(1.8F, DefenceRules.staminaABlockCosts(1, 3.0F), TOLERANCE);
    }

    @Test
    void aRowOfBlocksEndsAfterTwoSecondsWithoutOne() {
        assertEquals(4, DefenceRules.blocksInARowAfter(4, 40L));
        assertEquals(0, DefenceRules.blocksInARowAfter(4, 41L));
    }

    @Test
    void aBlockedBlowPushesAQuarterBlockAndItsOwnImpactAddsUpToOneMore() {
        assertEquals(0.25F, DefenceRules.pushOfABlockedBlow(false, 9.0F), TOLERANCE);
        assertEquals(0.45F, DefenceRules.pushOfABlockedBlow(true, 2.0F), TOLERANCE);
        assertEquals(1.25F, DefenceRules.pushOfABlockedBlow(true, 50.0F), TOLERANCE);
    }

    @Test
    void aBlowComesFromTheFrontWhenItsSourceLiesAheadOfTheLook() {
        assertTrue(DefenceRules.isFromTheFront(0.0D, 1.0D, 0.2D, 3.0D));
        assertTrue(DefenceRules.isFromTheFront(0.0D, 1.0D, 5.0D, 0.1D));
        assertFalse(DefenceRules.isFromTheFront(0.0D, 1.0D, 5.0D, 0.0D));
        assertFalse(DefenceRules.isFromTheFront(0.0D, 1.0D, 0.0D, -2.0D));
    }

    @Test
    void theTicksUntilContactFollowThePlaySpeedOfTheMove() {
        assertEquals(6, DefenceRules.ticksUntil(0.3F, 1.0F));
        assertEquals(3, DefenceRules.ticksUntil(0.3F, 2.0F));
        assertEquals(12, DefenceRules.ticksUntil(0.3F, 0.5F));
        assertEquals(1, DefenceRules.ticksUntil(0.01F, 1.0F));
        assertEquals(0, DefenceRules.ticksUntil(0.0F, 1.0F));
        assertEquals(0, DefenceRules.ticksUntil(-0.2F, 1.0F));
    }

    @Test
    void aGuardIsRaisedForABlowFromTheFrontThatLandsWithinTenTicks() {
        Standing guarding = standing(DodgeStyle.NONE, GuardStyle.GUARD, FULL);

        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(blow(10, FROM_THE_FRONT), guarding));
        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(blow(0, FROM_THE_FRONT), guarding));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(11, FROM_THE_FRONT), guarding));
    }

    @Test
    void aGuardIsNotRaisedForABlowFromBehindOrForAShot() {
        Standing guarding = standing(DodgeStyle.NONE, GuardStyle.GUARD, FULL);

        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(2, FROM_BEHIND), guarding));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(shot(2), guarding));
    }

    @Test
    void aGuardIsNotRaisedWithNothingToGuardWith() {
        Standing bareHanded = standing(DodgeStyle.NONE, GuardStyle.GUARD, false, false, FULL, 0, true);

        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(2, FROM_THE_FRONT), bareHanded));
    }

    @Test
    void aGuardIsNotRaisedWhenThePoolCannotPayForTheNextBlockOfTheRow() {
        Standing afterThreeBlocks = standing(DodgeStyle.NONE, GuardStyle.GUARD, true, false, 1.1F, 3, true);
        Standing withJustEnough = standing(DodgeStyle.NONE, GuardStyle.GUARD, true, false, 1.2F, 3, true);

        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(2, FROM_THE_FRONT), afterThreeBlocks));
        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(blow(2, FROM_THE_FRONT), withJustEnough));
    }

    @Test
    void aGuardIsNotRaisedAgainstABlowHeavierThanThePoolCanPayFor() {
        assertEquals(Response.NOTHING, DefenceRules.responseTo(heavyBlow(2, 10.0F), standing(DodgeStyle.NONE, GuardStyle.GUARD, 5.9F)));
        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(heavyBlow(2, 10.0F), standing(DodgeStyle.NONE, GuardStyle.GUARD, 6.0F)));
        assertEquals(Response.DODGE, DefenceRules.responseTo(heavyBlow(2, 10.0F), standing(DodgeStyle.STEP, GuardStyle.GUARD, 5.9F)));
    }

    @Test
    void aBrokenGuardIsWornOutUntilThePoolIsHalfFullAgain() {
        assertTrue(DefenceRules.staysWornOut(true, 7.4F));
        assertFalse(DefenceRules.staysWornOut(true, 7.5F));
        assertFalse(DefenceRules.staysWornOut(false, 0.0F));
    }

    @Test
    void aWornOutGuardIsNotRaisedAndABlowFromTheFrontIsDodgedInstead() {
        Standing wornOut = standing(DodgeStyle.NONE, GuardStyle.GUARD, true, true, 7.0F, 0, true);
        Standing wornOutWithAStep = standing(DodgeStyle.STEP, GuardStyle.GUARD, true, true, 7.0F, 0, true);

        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(2, FROM_THE_FRONT), wornOut));
        assertEquals(Response.DODGE, DefenceRules.responseTo(blow(2, FROM_THE_FRONT), wornOutWithAStep));
    }

    @Test
    void aBlowIsDodgedInItsLastThreeTicksAndAShotInItsLastFour() {
        Standing stepping = standing(DodgeStyle.STEP, GuardStyle.NONE, FULL);

        assertEquals(Response.DODGE, DefenceRules.responseTo(blow(3, FROM_THE_FRONT), stepping));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(4, FROM_THE_FRONT), stepping));
        assertEquals(Response.DODGE, DefenceRules.responseTo(shot(4), stepping));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(shot(5), stepping));
    }

    @Test
    void aDodgeNeedsThePoolToCoverItsCost() {
        assertEquals(Response.DODGE, DefenceRules.responseTo(blow(1, FROM_THE_FRONT), standing(DodgeStyle.STEP, GuardStyle.NONE, 3.0F)));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(1, FROM_THE_FRONT), standing(DodgeStyle.STEP, GuardStyle.NONE, 2.9F)));
        assertEquals(Response.DODGE, DefenceRules.responseTo(blow(1, FROM_THE_FRONT), standing(DodgeStyle.ROLL, GuardStyle.NONE, 4.0F)));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(1, FROM_THE_FRONT), standing(DodgeStyle.ROLL, GuardStyle.NONE, 3.9F)));
    }

    @Test
    void withBothChosenABlowFromTheFrontIsGuardedAndTheRestIsDodged() {
        Standing both = standing(DodgeStyle.ROLL, GuardStyle.GUARD, FULL);

        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(blow(2, FROM_THE_FRONT), both));
        assertEquals(Response.DODGE, DefenceRules.responseTo(blow(2, FROM_BEHIND), both));
        assertEquals(Response.DODGE, DefenceRules.responseTo(shot(2), both));
    }

    @Test
    void withBothChosenAndNothingToGuardWithABlowFromTheFrontIsDodged() {
        Standing withADagger = standing(DodgeStyle.STEP, GuardStyle.GUARD, false, false, FULL, 0, true);

        assertEquals(Response.DODGE, DefenceRules.responseTo(blow(2, FROM_THE_FRONT), withADagger));
    }

    @Test
    void nothingIsDoneWithNeitherChosen() {
        Standing plain = standing(DodgeStyle.NONE, GuardStyle.NONE, FULL);

        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(0, FROM_THE_FRONT), plain));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(shot(0), plain));
    }

    @Test
    void nothingIsDoneWhileAnotherMoveHoldsTheCompanion() {
        Standing midMove = standing(DodgeStyle.ROLL, GuardStyle.GUARD, true, false, FULL, 0, false);

        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(1, FROM_THE_FRONT), midMove));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(shot(1), midMove));
    }

    @Test
    void nothingIsDoneWithoutABlowOnItsWay() {
        Standing both = standing(DodgeStyle.ROLL, GuardStyle.GUARD, FULL);

        assertEquals(Response.NOTHING, DefenceRules.responseTo(null, both));
    }

    @Test
    void aGuardStaysUpWhileABlowItGuardsIsOnItsWayAndSixTicksAfterTheLast() {
        Standing guarding = standing(DodgeStyle.NONE, GuardStyle.GUARD, FULL);

        assertTrue(DefenceRules.keepsTheGuardUp(blow(8, FROM_THE_FRONT), guarding, 99L));
        assertTrue(DefenceRules.keepsTheGuardUp(null, guarding, 6L));
        assertFalse(DefenceRules.keepsTheGuardUp(null, guarding, 7L));
    }

    @Test
    void aGuardComesDownAtOnceBeforeABlowFromTheFrontThatThePoolCannotPayFor() {
        Standing guarding = standing(DodgeStyle.NONE, GuardStyle.GUARD, 5.9F);

        assertFalse(DefenceRules.keepsTheGuardUp(heavyBlow(4, 10.0F), guarding, 0L));
        assertTrue(DefenceRules.keepsTheGuardUp(blow(4, FROM_THE_FRONT), guarding, 0L));
    }

    @Test
    void aGuardStaysUpItsSixTicksWhileOnlyAShotOrABlowFromBehindIsOnItsWay() {
        Standing guarding = standing(DodgeStyle.NONE, GuardStyle.GUARD, FULL);

        assertTrue(DefenceRules.keepsTheGuardUp(shot(2), guarding, 3L));
        assertTrue(DefenceRules.keepsTheGuardUp(blow(2, FROM_BEHIND), guarding, 3L));
        assertFalse(DefenceRules.keepsTheGuardUp(blow(2, FROM_BEHIND), guarding, 7L));
    }

    @Test
    void aGuardComesDownWhenThePoolCannotPayForAnotherPlainBlock() {
        Standing afterThreeBlocks = standing(DodgeStyle.NONE, GuardStyle.GUARD, true, false, 1.1F, 3, true);
        Standing withJustEnough = standing(DodgeStyle.NONE, GuardStyle.GUARD, true, false, 1.2F, 3, true);

        assertFalse(DefenceRules.keepsTheGuardUp(null, afterThreeBlocks, 0L));
        assertTrue(DefenceRules.keepsTheGuardUp(null, withJustEnough, 0L));
    }

    @Test
    void aBlowIsDodgedBackFirstAndAShotAsideFirst() {
        assertEquals(List.of(Side.BACK, Side.LEFT, Side.RIGHT), DefenceRules.sidesToTry(false, true));
        assertEquals(List.of(Side.BACK, Side.RIGHT, Side.LEFT), DefenceRules.sidesToTry(false, false));
        assertEquals(List.of(Side.LEFT, Side.RIGHT, Side.BACK), DefenceRules.sidesToTry(true, true));
        assertEquals(List.of(Side.RIGHT, Side.LEFT, Side.BACK), DefenceRules.sidesToTry(true, false));
    }

    @Test
    void aShotFlyingStraightAtTheBodyArrivesWhenItHasCoveredTheWay() {
        assertEquals(4, DefenceRules.ticksUntilAShotArrives(8.0D, -1.0D, 0.0D, 2.0D, 0.0D, 0.0D, HALF_WIDTH, HEIGHT));
        assertEquals(3, DefenceRules.ticksUntilAShotArrives(0.0D, -1.0D, -4.5D, 0.0D, 0.0D, -1.6D, HALF_WIDTH, HEIGHT));
    }

    @Test
    void aShotFlyingAwayNeverArrives() {
        assertEquals(DefenceRules.NEVER, DefenceRules.ticksUntilAShotArrives(8.0D, -1.0D, 0.0D, -2.0D, 0.0D, 0.0D, HALF_WIDTH, HEIGHT));
    }

    @Test
    void aShotThatPassesMoreThanHalfABlockBesideTheBodyNeverArrives() {
        assertEquals(3, DefenceRules.ticksUntilAShotArrives(6.0D, -1.0D, 0.7D, 2.0D, 0.0D, 0.0D, HALF_WIDTH, HEIGHT));
        assertEquals(DefenceRules.NEVER, DefenceRules.ticksUntilAShotArrives(6.0D, -1.0D, 0.9D, 2.0D, 0.0D, 0.0D, HALF_WIDTH, HEIGHT));
    }

    @Test
    void aShotThatPassesOverTheHeadOrUnderTheFeetNeverArrives() {
        assertEquals(DefenceRules.NEVER, DefenceRules.ticksUntilAShotArrives(6.0D, -3.0D, 0.0D, 2.0D, 0.0D, 0.0D, HALF_WIDTH, HEIGHT));
        assertEquals(DefenceRules.NEVER, DefenceRules.ticksUntilAShotArrives(6.0D, 1.0D, 0.0D, 2.0D, 0.0D, 0.0D, HALF_WIDTH, HEIGHT));
    }

    @Test
    void aShotThatDropsOntoTheBodyOnItsWayStillArrives() {
        assertEquals(4, DefenceRules.ticksUntilAShotArrives(8.0D, -2.5D, 0.0D, 2.0D, 0.0D, 0.0D, HALF_WIDTH, HEIGHT));
    }

    @Test
    void somethingSlowerThanHalfABlockATickIsNotAShot() {
        assertEquals(DefenceRules.NEVER, DefenceRules.ticksUntilAShotArrives(1.0D, -1.0D, 0.0D, 0.4D, 0.0D, 0.0D, HALF_WIDTH, HEIGHT));
        assertEquals(DefenceRules.NEVER, DefenceRules.ticksUntilAShotArrives(0.0D, -4.0D, 0.0D, 0.0D, -2.0D, 0.0D, HALF_WIDTH, HEIGHT));
    }

    @Test
    void aParryingGuardIsRaisedTenTicksAheadLikeAPlainGuard() {
        Standing withASword = withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.PARRYING, FULL, 0);

        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(blow(10, FROM_THE_FRONT), withASword));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(11, FROM_THE_FRONT), withASword));
    }

    @Test
    void aParryingCompanionHoldsItsNextSwingBackFromTenTicksBeforeABlowItCouldGuard() {
        Standing withASword = withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.PARRYING, FULL, 0);

        assertTrue(holdsItsSwingBackInADuel(blow(10, FROM_THE_FRONT), withASword));
        assertTrue(holdsItsSwingBackInADuel(blow(6, FROM_THE_FRONT), withASword));
        assertTrue(holdsItsSwingBackInADuel(shot(6), withASword));
        assertFalse(holdsItsSwingBackInADuel(blow(11, FROM_THE_FRONT), withASword));
        assertFalse(holdsItsSwingBackInADuel(blow(6, FROM_BEHIND), withASword));
        assertFalse(holdsItsSwingBackInADuel(blast(6, 10.0F), withASword));
        assertFalse(holdsItsSwingBackInADuel(null, withASword));
    }

    @Test
    void theNextSwingIsHeldBackForAParryEvenInTheMiddleOfAMoveSoThatAComboStopsThere() {
        Standing parryingMidMove = new Standing(
                DodgeStyle.NONE, GuardStyle.PARRYING, true, true, false, FULL, 0, GUARD_DOWN, LONG_AGO, false, false, 0.0F, false);

        assertTrue(holdsItsSwingBackInADuel(blow(6, FROM_THE_FRONT), parryingMidMove));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(6, FROM_THE_FRONT), parryingMidMove));
    }

    @Test
    void aSwingIsHeldBackForAParryOnlyWhileAtMostOneEnemyIsNearby() {
        Standing withASword = withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.PARRYING, FULL, 0);
        Blow soon = blow(6, FROM_THE_FRONT);

        assertTrue(DefenceRules.holdsTheNextSwingBackForAParry(shot(6), withASword, 0));
        assertTrue(DefenceRules.holdsTheNextSwingBackForAParry(soon, withASword, 1));
        assertFalse(DefenceRules.holdsTheNextSwingBackForAParry(soon, withASword, 2));
        assertFalse(DefenceRules.holdsTheNextSwingBackForAParry(soon, withASword, 4));
    }

    @Test
    void theGuardComesDownAfterAParryOnlyInADuelAndStaysUpAmongSeveralEnemies() {
        assertTrue(DefenceRules.lowersTheGuardAfterAParry(0));
        assertTrue(DefenceRules.lowersTheGuardAfterAParry(1));
        assertFalse(DefenceRules.lowersTheGuardAfterAParry(2));
    }

    @Test
    void noSwingIsHeldBackForABlowThatComesTooSoonAfterAParryToBeParried() {
        assertFalse(holdsItsSwingBackInADuel(blow(6, FROM_THE_FRONT), parrying(GUARD_DOWN, 10L, FULL)));
        assertFalse(holdsItsSwingBackInADuel(blow(9, FROM_THE_FRONT), parrying(GUARD_DOWN, 12L, FULL)));
        assertTrue(holdsItsSwingBackInADuel(blow(10, FROM_THE_FRONT), parrying(GUARD_DOWN, 12L, FULL)));
        assertTrue(holdsItsSwingBackInADuel(blow(6, FROM_THE_FRONT), parrying(GUARD_DOWN, 17L, FULL)));
    }

    @Test
    void noSwingIsHeldBackForAParryWithoutAParryingWeaponOrWithAWornOutGuard() {
        Blow soon = blow(6, FROM_THE_FRONT);
        Standing parryingWithAnAxe = standing(DodgeStyle.NONE, GuardStyle.PARRYING, FULL);
        Standing guardingWithASword = withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.GUARD, FULL, 0);
        Standing withAnImpactGuard = withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.IMPACT_GUARD, FULL, 0);
        Standing parryingWornOut = new Standing(
                DodgeStyle.NONE, GuardStyle.PARRYING, true, true, true, FULL, 0, GUARD_DOWN, LONG_AGO, true, false, 0.0F, false);

        assertFalse(holdsItsSwingBackInADuel(soon, parryingWithAnAxe));
        assertFalse(holdsItsSwingBackInADuel(soon, guardingWithASword));
        assertFalse(holdsItsSwingBackInADuel(soon, withAnImpactGuard));
        assertFalse(holdsItsSwingBackInADuel(soon, parryingWornOut));
    }

    @Test
    void aParryingGuardWithAWeaponThatCannotParryGuardsLikeAPlainGuard() {
        Standing withAnAxe = standing(DodgeStyle.NONE, GuardStyle.PARRYING, FULL);

        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(blow(10, FROM_THE_FRONT), withAnAxe));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(shot(2), withAnAxe));
        assertFalse(DefenceRules.wouldBeParried(blow(2, FROM_THE_FRONT), withAnAxe));
        assertFalse(DefenceRules.timesAParry(blow(2, FROM_THE_FRONT), withAnAxe, LONG_AGO));
        assertFalse(DefenceRules.timesAParry(
                blow(2, FROM_THE_FRONT), withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.GUARD, FULL, 0), LONG_AGO));
    }

    @Test
    void aBlowIsParriedWhenItLandsFewerThanEightTicksAfterTheParryWasTimed() {
        assertTrue(DefenceRules.isParried(0L));
        assertTrue(DefenceRules.isParried(7L));
        assertFalse(DefenceRules.isParried(8L));
    }

    @Test
    void anotherParryIsPossibleOnlyMoreThanSixteenTicksAfterTheLast() {
        assertFalse(DefenceRules.mayParryAgain(16L));
        assertTrue(DefenceRules.mayParryAgain(17L));
    }

    @Test
    void aParryIsTimedFromFiveTicksBeforeABlowOrAShotFromTheFrontLands() {
        Standing rested = parrying(GUARD_UP, LONG_AGO, FULL);

        assertTrue(DefenceRules.timesAParry(blow(5, FROM_THE_FRONT), rested, LONG_AGO));
        assertTrue(DefenceRules.timesAParry(shot(3), rested, LONG_AGO));
        assertFalse(DefenceRules.timesAParry(blow(6, FROM_THE_FRONT), rested, LONG_AGO));
        assertFalse(DefenceRules.timesAParry(blow(3, FROM_BEHIND), rested, LONG_AGO));
        assertFalse(DefenceRules.timesAParry(blast(3, 10.0F), rested, LONG_AGO));
        assertFalse(DefenceRules.timesAParry(null, rested, LONG_AGO));
    }

    @Test
    void aParryIsNotTimedAnewWhileTheLastTimingStillHoldsNorTooSoonAfterAParry() {
        Blow soon = blow(3, FROM_THE_FRONT);

        assertFalse(DefenceRules.timesAParry(soon, parrying(GUARD_UP, LONG_AGO, FULL), 7L));
        assertTrue(DefenceRules.timesAParry(soon, parrying(GUARD_UP, LONG_AGO, FULL), 8L));
        assertFalse(DefenceRules.timesAParry(soon, parrying(GUARD_UP, 16L, FULL), LONG_AGO));
        assertTrue(DefenceRules.timesAParry(soon, parrying(GUARD_UP, 17L, FULL), LONG_AGO));
    }

    @Test
    void aBlowWouldBeParriedWhenTheLastParryIsLongEnoughAgoByTheTimeTheNextIsTimed() {
        assertTrue(DefenceRules.wouldBeParried(blow(5, FROM_THE_FRONT), parrying(GUARD_DOWN, 17L, FULL)));
        assertFalse(DefenceRules.wouldBeParried(blow(5, FROM_THE_FRONT), parrying(GUARD_DOWN, 16L, FULL)));
        assertTrue(DefenceRules.wouldBeParried(blow(10, FROM_THE_FRONT), parrying(GUARD_DOWN, 12L, FULL)));
        assertFalse(DefenceRules.wouldBeParried(blow(9, FROM_THE_FRONT), parrying(GUARD_DOWN, 12L, FULL)));
    }

    @Test
    void aParryCostsATenthOfTheImpactAndNeedsNoStaminaToBeTried() {
        assertEquals(0.3F, DefenceRules.staminaAParryCosts(3.0F), TOLERANCE);
        assertEquals(0.0F, DefenceRules.staminaTheGuardNeedsFor(heavyBlow(5, 10.0F), parrying(GUARD_DOWN, LONG_AGO, 0.0F)), TOLERANCE);
        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(heavyBlow(5, 10.0F), parrying(GUARD_DOWN, LONG_AGO, 0.0F)));
    }

    @Test
    void aBlowThatComesTooSoonAfterAParryIsGuardedOnlyWhenThePoolCanPayForAPlainBlock() {
        assertEquals(6.0F, DefenceRules.staminaTheGuardNeedsFor(heavyBlow(2, 10.0F), parrying(GUARD_DOWN, 10L, FULL)), TOLERANCE);
        assertEquals(Response.NOTHING, DefenceRules.responseTo(heavyBlow(2, 10.0F), parrying(GUARD_DOWN, 10L, 5.9F)));
        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(heavyBlow(2, 10.0F), parrying(GUARD_DOWN, 10L, 6.0F)));
    }

    @Test
    void aParryingGuardIsRaisedForAShotFromTheFrontButNotForABlast() {
        Standing withASword = withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.PARRYING, FULL, 0);

        assertTrue(DefenceRules.guardStops(Kind.SHOT, withASword));
        assertFalse(DefenceRules.guardStops(Kind.BLAST, withASword));
        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(shot(5), withASword));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blast(5, 4.0F), withASword));
    }

    @Test
    void aPlainGuardStopsNeitherShotsNorBlasts() {
        Standing guarding = standing(DodgeStyle.NONE, GuardStyle.GUARD, FULL);

        assertTrue(DefenceRules.guardStops(Kind.STRIKE, guarding));
        assertFalse(DefenceRules.guardStops(Kind.SHOT, guarding));
        assertFalse(DefenceRules.guardStops(Kind.BLAST, guarding));
    }

    @Test
    void eachImpactGuardBlockInARowAddsAFifthOfAPointForEachPointOfImpact() {
        assertEquals(0.2F, DefenceRules.staminaEachBlockInARowAdds(true), TOLERANCE);
        assertEquals(0.6F, DefenceRules.staminaEachBlockInARowAdds(false), TOLERANCE);
        assertEquals(0.1F, DefenceRules.staminaABlockCosts(DefenceRules.staminaEachBlockInARowAdds(true), 1, 0.5F), TOLERANCE);
        assertEquals(1.2F, DefenceRules.staminaABlockCosts(DefenceRules.staminaEachBlockInARowAdds(true), 3, 2.0F), TOLERANCE);
    }

    @Test
    void anImpactGuardWithItsWeaponPaysTheCheaperPriceAndAnotherWeaponThePlainOne() {
        assertEquals(2.0F, DefenceRules.staminaTheGuardNeedsFor(
                heavyBlow(2, 10.0F), withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.IMPACT_GUARD, FULL, 0)), TOLERANCE);
        assertEquals(6.0F, DefenceRules.staminaTheGuardNeedsFor(heavyBlow(2, 10.0F), standing(DodgeStyle.NONE, GuardStyle.IMPACT_GUARD, FULL)), TOLERANCE);
    }

    @Test
    void anImpactGuardWithItsWeaponIsRaisedForShotsAndBlastsFromTheFront() {
        Standing withAGreatsword = withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.IMPACT_GUARD, FULL, 0);
        Standing withASword = standing(DodgeStyle.NONE, GuardStyle.IMPACT_GUARD, FULL);

        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(shot(10), withAGreatsword));
        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(blast(10, 20.0F), withAGreatsword));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blast(11, 20.0F), withAGreatsword));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(shot(2), withASword));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blast(2, 20.0F), withASword));
    }

    @Test
    void anImpactGuardIsNotRaisedForABlastHeavierThanThePoolCanPayFor() {
        assertEquals(Response.RAISE_THE_GUARD, DefenceRules.responseTo(
                blast(5, 40.0F), withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.IMPACT_GUARD, 8.0F, 0)));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(
                blast(5, 40.0F), withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.IMPACT_GUARD, 7.9F, 0)));
    }

    @Test
    void aBlastIsNeverDodged() {
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blast(1, 20.0F), standing(DodgeStyle.ROLL, GuardStyle.NONE, FULL)));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(
                blast(1, 40.0F), withTheWeaponOfItsGuard(DodgeStyle.ROLL, GuardStyle.IMPACT_GUARD, 7.9F, 0)));
    }

    @Test
    void anImpactGuardStaysUpBeforeAShotOrABlastItGuards() {
        Standing withAGreatsword = withTheWeaponOfItsGuard(DodgeStyle.NONE, GuardStyle.IMPACT_GUARD, FULL, 0);

        assertTrue(DefenceRules.keepsTheGuardUp(shot(9), withAGreatsword, 99L));
        assertTrue(DefenceRules.keepsTheGuardUp(blast(20, 20.0F), withAGreatsword, 99L));
    }

    @Test
    void aDodgeThePoolCoversIsPaidInStaminaAlone() {
        assertEquals(new DodgeBill(3.0F, 0.0F, false), DefenceRules.billForADodge(DodgeStyle.STEP, 5.0F, false, false));
        assertEquals(new DodgeBill(4.0F, 0.0F, false), DefenceRules.billForADodge(DodgeStyle.ROLL, 4.0F, true, false));
    }

    @Test
    void aDodgeThePoolCannotCoverTakesTheFreeDodgeWhenThereIsOne() {
        assertEquals(new DodgeBill(0.0F, 0.0F, true), DefenceRules.billForADodge(DodgeStyle.ROLL, 1.0F, true, false));
    }

    @Test
    void aDodgeThePoolCannotCoverOtherwiseTakesTheRestFromHealth() {
        assertEquals(new DodgeBill(1.0F, 2.0F, false), DefenceRules.billForADodge(DodgeStyle.STEP, 1.0F, false, false));
        assertEquals(new DodgeBill(0.0F, 4.0F, false), DefenceRules.billForADodge(DodgeStyle.ROLL, 0.0F, false, false));
    }

    @Test
    void aDodgeOutOfAStaggerUsesTheFreeDodgeAndStillCostsItsStamina() {
        assertEquals(new DodgeBill(3.0F, 0.0F, true), DefenceRules.billForADodge(DodgeStyle.STEP, 5.0F, true, true));
    }

    @Test
    void aDodgeIsBegunWhenStaminaAndTheHealthItMaySpendCoverItTogether() {
        assertEquals(Response.DODGE, DefenceRules.responseTo(blow(1, FROM_THE_FRONT), stepping(1.0F, 2.0F, false)));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(1, FROM_THE_FRONT), stepping(1.0F, 1.9F, false)));
    }

    @Test
    void aFreeDodgeIsBegunWithAnEmptyPool() {
        assertEquals(Response.DODGE, DefenceRules.responseTo(blow(1, FROM_THE_FRONT), stepping(0.0F, 0.0F, true)));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(1, FROM_THE_FRONT), stepping(0.0F, 0.0F, false)));
    }

    @Test
    void aCompanionThatMayDodgeOutOfWhatHoldsItDodgesButDoesNotRaiseItsGuard() {
        assertEquals(Response.DODGE, DefenceRules.responseTo(blow(2, FROM_THE_FRONT), heldByAMove(true)));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(8, FROM_THE_FRONT), heldByAMove(true)));
        assertEquals(Response.NOTHING, DefenceRules.responseTo(blow(2, FROM_THE_FRONT), heldByAMove(false)));
    }

    @Test
    void aCreeperBlastsThirtyTicksAfterItBeginsToSwell() {
        assertEquals(30, DefenceRules.ticksUntilACreeperBlasts(0.0F));
        assertEquals(16, DefenceRules.ticksUntilACreeperBlasts(0.5F));
        assertEquals(2, DefenceRules.ticksUntilACreeperBlasts(1.0F));
        assertEquals(0, DefenceRules.ticksUntilACreeperBlasts(1.2F));
    }

    @Test
    void aBlastDoesLessDamageTheFurtherAwayItIsAndNoneBeyondTwiceItsPower() {
        assertEquals(43.0F, DefenceRules.damageOfABlastAt(0.0D, DefenceRules.POWER_OF_A_CREEPER_BLAST), TOLERANCE);
        assertEquals(16.75F, DefenceRules.damageOfABlastAt(3.0D, DefenceRules.POWER_OF_A_CREEPER_BLAST), TOLERANCE);
        assertEquals(0.0F, DefenceRules.damageOfABlastAt(6.0D, DefenceRules.POWER_OF_A_CREEPER_BLAST), TOLERANCE);
        assertEquals(32.5F, DefenceRules.damageOfABlastAt(6.0D, DefenceRules.POWER_OF_A_CHARGED_CREEPER_BLAST), TOLERANCE);
    }
}
