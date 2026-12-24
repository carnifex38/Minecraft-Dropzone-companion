package com.dorosz.dropzone.sparring;

import com.dorosz.dropzone.sparring.SparringRole.AttackerKind;
import com.dorosz.dropzone.sparring.SparringRole.Blow;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SparringRoleTest {
    private static final Object BELL = "bell";
    private static final Object OTHER_BELL = "other bell";
    private static final SparringRole RED_FIGHTER = new SparringRole(BELL, SparringRules.RED, true);
    private static final SparringRole SECOND_RED_FIGHTER = new SparringRole(BELL, SparringRules.RED, true);
    private static final SparringRole BLUE_FIGHTER = new SparringRole(BELL, SparringRules.BLUE, true);
    private static final SparringRole BLUE_WAITING = new SparringRole(BELL, SparringRules.BLUE, false);
    private static final SparringRole BLUE_AT_ANOTHER_BELL = new SparringRole(OTHER_BELL, SparringRules.BLUE, true);
    private static final SparringRole OUTSIDER = null;

    @Test
    void onlyFightersOfDifferentSidesOfOneRunningMatchAreOpponents() {
        assertTrue(SparringRole.areOpponents(RED_FIGHTER, BLUE_FIGHTER));
        assertTrue(SparringRole.areOpponents(BLUE_FIGHTER, RED_FIGHTER));
        assertFalse(SparringRole.areOpponents(RED_FIGHTER, SECOND_RED_FIGHTER));
        assertFalse(SparringRole.areOpponents(RED_FIGHTER, BLUE_WAITING));
        assertFalse(SparringRole.areOpponents(RED_FIGHTER, BLUE_AT_ANOTHER_BELL));
        assertFalse(SparringRole.areOpponents(RED_FIGHTER, OUTSIDER));
        assertFalse(SparringRole.areOpponents(OUTSIDER, OUTSIDER));
    }

    @Test
    void aFighterTargetsOnlyOpponentsAndNobodyElseTargetsAFighter() {
        assertTrue(SparringRole.mayTarget(RED_FIGHTER, BLUE_FIGHTER));
        assertFalse(SparringRole.mayTarget(RED_FIGHTER, SECOND_RED_FIGHTER));
        assertFalse(SparringRole.mayTarget(RED_FIGHTER, OUTSIDER));
        assertFalse(SparringRole.mayTarget(OUTSIDER, RED_FIGHTER));
        assertFalse(SparringRole.mayTarget(BLUE_WAITING, RED_FIGHTER));
        assertTrue(SparringRole.mayTarget(OUTSIDER, OUTSIDER));
        assertTrue(SparringRole.mayTarget(BLUE_WAITING, OUTSIDER));
        assertTrue(SparringRole.mayTarget(OUTSIDER, BLUE_WAITING));
    }

    @Test
    void aFighterHurtsOnlyItsOpponents() {
        assertEquals(Blow.KEPT_ABOVE_YIELDING, SparringRole.judge(RED_FIGHTER, BLUE_FIGHTER, AttackerKind.ANYONE_ELSE));
        assertEquals(Blow.REFUSED, SparringRole.judge(RED_FIGHTER, SECOND_RED_FIGHTER, AttackerKind.ANYONE_ELSE));
        assertEquals(Blow.REFUSED, SparringRole.judge(RED_FIGHTER, OUTSIDER, AttackerKind.ANYONE_ELSE));
        assertEquals(Blow.REFUSED, SparringRole.judge(RED_FIGHTER, BLUE_WAITING, AttackerKind.ANYONE_ELSE));
        assertEquals(Blow.REFUSED, SparringRole.judge(RED_FIGHTER, BLUE_AT_ANOTHER_BELL, AttackerKind.ANYONE_ELSE));
    }

    @Test
    void outsidersCannotHurtAFighterButHostilesAndTheWorldCanDownToTheYieldingLine() {
        assertEquals(Blow.REFUSED, SparringRole.judge(OUTSIDER, RED_FIGHTER, AttackerKind.ANYONE_ELSE));
        assertEquals(Blow.REFUSED, SparringRole.judge(BLUE_WAITING, RED_FIGHTER, AttackerKind.ANYONE_ELSE));
        assertEquals(Blow.KEPT_ABOVE_YIELDING, SparringRole.judge(OUTSIDER, RED_FIGHTER, AttackerKind.HOSTILE_CREATURE));
        assertEquals(Blow.KEPT_ABOVE_YIELDING, SparringRole.judge(OUTSIDER, RED_FIGHTER, AttackerKind.NOTHING_ALIVE));
    }

    @Test
    void onlyATeammateInTheSameMatchSheltersAFighter() {
        assertTrue(SparringRole.mayShelter(SECOND_RED_FIGHTER, RED_FIGHTER));
        assertTrue(SparringRole.mayShelter(RED_FIGHTER, RED_FIGHTER));
        assertFalse(SparringRole.mayShelter(BLUE_FIGHTER, RED_FIGHTER));
        assertFalse(SparringRole.mayShelter(null, RED_FIGHTER));
        assertFalse(SparringRole.mayShelter(BLUE_WAITING, RED_FIGHTER));
        assertTrue(SparringRole.mayShelter(RED_FIGHTER, null));
        assertTrue(SparringRole.mayShelter(null, null));
    }

    @Test
    void everythingOutsideAMatchIsOrdinary() {
        assertEquals(Blow.ORDINARY, SparringRole.judge(OUTSIDER, OUTSIDER, AttackerKind.ANYONE_ELSE));
        assertEquals(Blow.ORDINARY, SparringRole.judge(OUTSIDER, BLUE_WAITING, AttackerKind.HOSTILE_CREATURE));
        assertEquals(Blow.ORDINARY, SparringRole.judge(BLUE_WAITING, OUTSIDER, AttackerKind.ANYONE_ELSE));
    }

    @Test
    void damageNeverTakesAFighterBelowOneHealth() {
        assertEquals(3.0F, SparringRole.damageKeepingAboveYielding(3.0F, 20.0F, 0.0F));
        assertEquals(19.0F, SparringRole.damageKeepingAboveYielding(1000.0F, 20.0F, 0.0F));
        assertEquals(23.0F, SparringRole.damageKeepingAboveYielding(1000.0F, 20.0F, 4.0F));
        assertEquals(0.0F, SparringRole.damageKeepingAboveYielding(5.0F, 1.0F, 0.0F));
        assertEquals(0.0F, SparringRole.damageKeepingAboveYielding(5.0F, 0.5F, 0.0F));
    }
}
