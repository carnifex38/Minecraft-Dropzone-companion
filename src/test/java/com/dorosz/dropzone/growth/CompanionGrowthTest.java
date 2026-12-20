package com.dorosz.dropzone.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.growth.state.CompanionGrowth;

class CompanionGrowthTest {
    @Test
    void aNewStateIsEmpty() {
        CompanionGrowth growth = new CompanionGrowth();
        assertTrue(growth.isEmpty());
        assertEquals(0, growth.combatXp());
        assertEquals(0, growth.pickCount());
        assertEquals(CompanionGrowth.CURRENT_VERSION, growth.version());
    }

    @Test
    void experienceStaysBetweenZeroAndTheCap() {
        CompanionGrowth growth = new CompanionGrowth();
        assertEquals(40, growth.addCombatXp(40, 100));
        assertEquals(100, growth.addCombatXp(500, 100));
        assertEquals(0, growth.addCombatXp(-1000, 100));
        assertEquals(100, growth.addCombatXp(Integer.MAX_VALUE, 100));
        growth.setCombatXp(-5);
        assertEquals(0, growth.combatXp());
    }

    @Test
    void picksAreStoredPerTrackAndTier() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("combat", 0, "dropzone:tough");
        growth.recordPick("combat", 2, "dropzone:momentum");
        growth.recordPick("heart", 0, "dropzone:cheerful");
        assertEquals(Optional.of("dropzone:tough"), growth.pickAt("combat", 0));
        assertEquals(Optional.empty(), growth.pickAt("combat", 1));
        assertEquals(Optional.empty(), growth.pickAt("other", 0));
        assertEquals(3, growth.pickCount());
        assertFalse(growth.isEmpty());
    }

    @Test
    void thePicksViewCannotBeUsedToEditTheState() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("combat", 0, "dropzone:tough");
        Map<String, Map<Integer, String>> view = growth.picksView();
        assertThrows(UnsupportedOperationException.class, () -> view.put("heart", Map.of()));
        assertThrows(UnsupportedOperationException.class, () -> view.get("combat").put(1, "dropzone:fierce"));
        assertEquals(1, growth.pickCount());
    }

    @Test
    void clearingPicksKeepsExperienceButClearingAllDoesNot() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.addCombatXp(300, 5345);
        growth.setTreeOverride("addon:elves");
        growth.recordPick("combat", 0, "dropzone:tough");

        growth.clearPicks();
        assertEquals(0, growth.pickCount());
        assertEquals(300, growth.combatXp());
        assertEquals("addon:elves", growth.treeOverride());

        growth.recordPick("combat", 0, "dropzone:tough");
        growth.clearAll();
        assertTrue(growth.isEmpty());
        assertEquals("", growth.treeOverride());
    }

    @Test
    void clearingOnePickKeepsEveryOtherPickAndBumpsTheRevision() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("heart", 3, "dropzone:endurance");
        growth.recordPick("heart", 4, "dropzone:spouse");
        growth.recordPick("combat", 0, "dropzone:tough");
        int revision = growth.structureRevision();

        assertTrue(growth.clearPick("heart", 4));
        assertEquals(Optional.empty(), growth.pickAt("heart", 4));
        assertEquals(Optional.of("dropzone:endurance"), growth.pickAt("heart", 3));
        assertEquals(Optional.of("dropzone:tough"), growth.pickAt("combat", 0));
        assertEquals(2, growth.pickCount());
        assertTrue(growth.structureRevision() > revision);

        int afterClear = growth.structureRevision();
        assertFalse(growth.clearPick("heart", 4));
        assertFalse(growth.clearPick("nowhere", 0));
        assertEquals(afterClear, growth.structureRevision());
    }

    @Test
    void clearingTheLastPickOfATrackRemovesTheTrack() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.recordPick("heart", 0, "dropzone:cheerful");
        assertTrue(growth.clearPick("heart", 0));
        assertTrue(growth.picksView().isEmpty());
        assertTrue(growth.isEmpty());
    }

    @Test
    void aMissingTreeOverrideReadsAsEmpty() {
        CompanionGrowth growth = new CompanionGrowth();
        growth.setTreeOverride(null);
        assertEquals("", growth.treeOverride());
    }
}
