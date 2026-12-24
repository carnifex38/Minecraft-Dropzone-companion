package com.dorosz.dropzone.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dorosz.dropzone.client.SwallowedUseClick.Aim;
import org.junit.jupiter.api.Test;

class SwallowedUseClickTest {
    @Test
    void anEmptyMainHandGetsItsClickBackOnACompanionAndOnTheModsOwnBlocks() {
        assertTrue(SwallowedUseClick.isGivenBack(false, true, true, Aim.COMPANION));
        assertTrue(SwallowedUseClick.isGivenBack(false, true, true, Aim.OWN_BLOCK));
    }

    @Test
    void aHeldMainHandItemLeavesTheOtherModsDecisionAlone() {
        assertFalse(SwallowedUseClick.isGivenBack(false, true, false, Aim.COMPANION));
        assertFalse(SwallowedUseClick.isGivenBack(false, true, false, Aim.OWN_BLOCK));
    }

    @Test
    void movingTheArenaTakesTheClickWhateverIsHeld() {
        assertTrue(SwallowedUseClick.isGivenBack(false, true, false, Aim.BLOCK_WHILE_MOVING_THE_ARENA));
        assertTrue(SwallowedUseClick.isGivenBack(false, true, true, Aim.BLOCK_WHILE_MOVING_THE_ARENA));
    }

    @Test
    void nothingElseIsEverGivenBack() {
        assertFalse(SwallowedUseClick.isGivenBack(false, true, true, Aim.SOMETHING_ELSE));
    }

    @Test
    void thePartyWheelsOwnGuardAndTheOffHandPassStaySwallowed() {
        for (Aim aim : Aim.values()) {
            assertFalse(SwallowedUseClick.isGivenBack(true, true, true, aim));
            assertFalse(SwallowedUseClick.isGivenBack(false, false, true, aim));
        }
    }
}
