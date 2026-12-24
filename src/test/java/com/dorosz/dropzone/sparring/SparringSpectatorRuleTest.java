package com.dorosz.dropzone.sparring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SparringSpectatorRuleTest {
    @Test
    void naturalCallsOnlyIdleCompanionsNearTheArena() {
        assertTrue(SparringSpectatorRule.NATURAL.calls(true, true, false, true));
        assertFalse(SparringSpectatorRule.NATURAL.calls(true, false, false, true));
        assertFalse(SparringSpectatorRule.NATURAL.calls(false, true, true, true));
    }

    @Test
    void offCallsNobody() {
        assertFalse(SparringSpectatorRule.OFF.callsAnyone());
        assertFalse(SparringSpectatorRule.OFF.calls(true, true, true, true));
    }

    @Test
    void everyoneCallsTheWholeBaseButNotThoseWhoCannotCome() {
        assertTrue(SparringSpectatorRule.EVERYONE.calls(false, false, true, true));
        assertTrue(SparringSpectatorRule.EVERYONE.calls(true, false, false, true));
        assertFalse(SparringSpectatorRule.EVERYONE.calls(false, false, false, true));
        assertFalse(SparringSpectatorRule.EVERYONE.calls(true, true, true, false));
    }

    @Test
    void theRuleCyclesAndAnUnknownSavedNameLoadsAsNatural() {
        assertEquals(SparringSpectatorRule.OFF, SparringSpectatorRule.NATURAL.next());
        assertEquals(SparringSpectatorRule.EVERYONE, SparringSpectatorRule.OFF.next());
        assertEquals(SparringSpectatorRule.NATURAL, SparringSpectatorRule.EVERYONE.next());
        assertEquals(SparringSpectatorRule.NATURAL, SparringSpectatorRule.byName(""));
        assertEquals(SparringSpectatorRule.NATURAL, SparringSpectatorRule.byIndex(9));
    }
}
