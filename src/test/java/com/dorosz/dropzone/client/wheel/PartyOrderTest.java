package com.dorosz.dropzone.client.wheel;

import java.util.Optional;

import com.dorosz.dropzone.homebase.PartyOrderKind;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PartyOrderTest {
    @Test
    void followHoldAndStanceAreSentAndAttackIsNot() {
        assertEquals(Optional.empty(), PartyOrder.ATTACK.sentKind());
        assertEquals(Optional.of(PartyOrderKind.FOLLOW), PartyOrder.FOLLOW.sentKind());
        assertEquals(Optional.of(PartyOrderKind.HOLD), PartyOrder.HOLD.sentKind());
        assertEquals(Optional.of(PartyOrderKind.NEXT_STANCE), PartyOrder.STANCE.sentKind());
    }
}
