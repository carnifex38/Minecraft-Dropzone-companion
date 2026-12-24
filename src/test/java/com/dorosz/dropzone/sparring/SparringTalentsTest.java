package com.dorosz.dropzone.sparring;

import com.dorosz.dropzone.growth.GrowthMeter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SparringTalentsTest {
    @Test
    void eachRuleLetsTheRightTracksThrough() {
        assertTrue(SparringTalents.ALL.allows(GrowthMeter.COMBAT_LEVEL));
        assertTrue(SparringTalents.ALL.allows(GrowthMeter.BOND));
        assertTrue(SparringTalents.COMBAT_ONLY.allows(GrowthMeter.COMBAT_LEVEL));
        assertFalse(SparringTalents.COMBAT_ONLY.allows(GrowthMeter.BOND));
        assertFalse(SparringTalents.OFF.allows(GrowthMeter.COMBAT_LEVEL));
        assertFalse(SparringTalents.OFF.allows(GrowthMeter.BOND));
    }

    @Test
    void theRuleCyclesThroughAllThreeAndUnknownValuesFallBackToTheDefault() {
        assertEquals(SparringTalents.COMBAT_ONLY, SparringTalents.DEFAULT);
        assertEquals(SparringTalents.DEFAULT, SparringTalents.DEFAULT.next().next().next());
        assertEquals(SparringTalents.DEFAULT, SparringTalents.byIndex(9));
        assertEquals(SparringTalents.DEFAULT, SparringTalents.byName("NOPE"));
        assertEquals(SparringTalents.OFF, SparringTalents.byName("OFF"));
        assertFalse(SparringTalents.isAllowed(-1));
    }
}
