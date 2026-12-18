package com.dorosz.dropzone.client.wheel;

import java.util.Optional;

import com.dorosz.dropzone.homebase.PartyOrderKind;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyOrderTest {
    @Test
    void followHoldAndStanceAreSentSimplyWhileAttackAndMoveNeedAnAim() {
        assertEquals(Optional.empty(), PartyOrder.ATTACK.sentKind());
        assertEquals(Optional.empty(), PartyOrder.MOVE.sentKind());
        assertTrue(PartyOrder.ATTACK.needsAim());
        assertTrue(PartyOrder.MOVE.needsAim());
        assertFalse(PartyOrder.FOLLOW.needsAim());
        assertFalse(PartyOrder.HOLD.needsAim());
        assertFalse(PartyOrder.STANCE.needsAim());
        assertEquals(Optional.of(PartyOrderKind.FOLLOW), PartyOrder.FOLLOW.sentKind());
        assertEquals(Optional.of(PartyOrderKind.HOLD), PartyOrder.HOLD.sentKind());
        assertEquals(Optional.of(PartyOrderKind.NEXT_STANCE), PartyOrder.STANCE.sentKind());
    }

    @Test
    void theSliceWidthSharesTheFullTurnBetweenEveryOrder() {
        assertEquals(360.0D, PartyOrder.sliceDegrees() * PartyOrder.values().length, 1.0E-9D);
        assertEquals(PartyOrder.ATTACK, PartyOrder.atSliceIndex(-PartyOrder.values().length));
        assertEquals(PartyOrder.MOVE, PartyOrder.atSliceIndex(3));
    }

    @Test
    void onlyTheStanceSliceHoldsTheWheelOnScreenAfterARelease() {
        for (PartyOrder order : PartyOrder.values()) {
            long expected = order == PartyOrder.STANCE ? PartyOrder.STANCE_CONFIRMATION_HOLD_MILLIS : 0L;
            org.junit.jupiter.api.Assertions.assertEquals(expected, order.confirmationHoldMillis(), order + " hold");
        }
        org.junit.jupiter.api.Assertions.assertTrue(PartyOrder.STANCE_CONFIRMATION_HOLD_MILLIS >= 300L, "long enough to read");
        org.junit.jupiter.api.Assertions.assertTrue(PartyOrder.STANCE_CONFIRMATION_HOLD_MILLIS <= 800L, "short enough not to get in the way");
    }
}
