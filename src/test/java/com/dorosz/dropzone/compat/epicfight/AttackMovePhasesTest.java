package com.dorosz.dropzone.compat.epicfight;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AttackMovePhasesTest {
    private static final int NO_MOVE = 0;

    @Test
    void aCompanionSwingsTowardsContactWhileItDrawsBackAndWhileTheWeaponComesRound() {
        assertTrue(AttackMovePhases.isSwingingTowardsContact(AttackMovePhases.ANTICIPATION));
        assertTrue(AttackMovePhases.isSwingingTowardsContact(AttackMovePhases.CONTACT));
        assertFalse(AttackMovePhases.isSwingingTowardsContact(AttackMovePhases.RECOVERY));
        assertFalse(AttackMovePhases.isSwingingTowardsContact(NO_MOVE));
    }

    @Test
    void contactEndsWhenTheWeaponGoesFromComingRoundToRecovering() {
        assertTrue(AttackMovePhases.contactJustEnded(AttackMovePhases.CONTACT, AttackMovePhases.RECOVERY));
    }

    @Test
    void contactThatFitsInsideOneTickStillEnds() {
        assertTrue(AttackMovePhases.contactJustEnded(AttackMovePhases.ANTICIPATION, AttackMovePhases.RECOVERY));
    }

    @Test
    void contactHasNotEndedWhileTheWeaponIsStillComingRound() {
        assertFalse(AttackMovePhases.contactJustEnded(AttackMovePhases.ANTICIPATION, AttackMovePhases.CONTACT));
        assertFalse(AttackMovePhases.contactJustEnded(AttackMovePhases.CONTACT, AttackMovePhases.CONTACT));
    }

    @Test
    void contactEndsOnceAndNotAgainWhileTheCompanionRecovers() {
        assertFalse(AttackMovePhases.contactJustEnded(AttackMovePhases.RECOVERY, AttackMovePhases.RECOVERY));
        assertFalse(AttackMovePhases.contactJustEnded(AttackMovePhases.RECOVERY, NO_MOVE));
    }

    @Test
    void aMoveCutShortBeforeContactEndsNothing() {
        assertFalse(AttackMovePhases.contactJustEnded(AttackMovePhases.ANTICIPATION, NO_MOVE));
        assertFalse(AttackMovePhases.contactJustEnded(AttackMovePhases.CONTACT, NO_MOVE));
    }

    @Test
    void theSecondStrikeOfOneMoveEndsItsOwnContact() {
        assertFalse(AttackMovePhases.contactJustEnded(AttackMovePhases.RECOVERY, AttackMovePhases.ANTICIPATION));
        assertTrue(AttackMovePhases.contactJustEnded(AttackMovePhases.CONTACT, AttackMovePhases.RECOVERY));
    }

    @Test
    void anAimedTargetTheWeaponSwungOverIsOwedAHitWhileItStaysWithinReach() {
        assertTrue(AttackMovePhases.owesTheAimedTargetAHit(false, 0, 1, true));
    }

    @Test
    void anAimedTargetTheWeaponAlreadyReachedIsOwedNothingMore() {
        assertFalse(AttackMovePhases.owesTheAimedTargetAHit(true, 1, 1, true));
        assertFalse(AttackMovePhases.owesTheAimedTargetAHit(true, 0, 1, true));
    }

    @Test
    void anAimedTargetThatSteppedOutOfReachIsMissed() {
        assertFalse(AttackMovePhases.owesTheAimedTargetAHit(false, 0, 1, false));
    }

    @Test
    void aSwingThatSpentItsStrikesOnAnotherCreatureOwesTheAimedTargetNothing() {
        assertFalse(AttackMovePhases.owesTheAimedTargetAHit(false, 1, 1, true));
    }

    @Test
    void aWeaponThatStrikesSeveralCreaturesStillOwesTheAimedTargetItsHit() {
        assertTrue(AttackMovePhases.owesTheAimedTargetAHit(false, 1, 3, true));
    }
}
