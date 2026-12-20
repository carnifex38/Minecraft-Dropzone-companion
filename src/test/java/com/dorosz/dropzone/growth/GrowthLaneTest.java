package com.dorosz.dropzone.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.entity.CombatProfile;

class GrowthLaneTest {
    @Test
    void everyProfileGetsTheLanesItActuallyFightsWith() {
        assertEquals(EnumSet.of(GrowthLane.ALL, GrowthLane.MELEE), GrowthLane.activeFor(CombatProfile.MELEE));
        assertEquals(EnumSet.of(GrowthLane.ALL, GrowthLane.RANGED), GrowthLane.activeFor(CombatProfile.RANGED));
        assertEquals(EnumSet.of(GrowthLane.ALL, GrowthLane.RANGED), GrowthLane.activeFor(CombatProfile.RANGER));
        assertEquals(EnumSet.of(GrowthLane.ALL, GrowthLane.MAGIC), GrowthLane.activeFor(CombatProfile.SPELLCASTER));
        assertEquals(EnumSet.of(GrowthLane.ALL, GrowthLane.MAGIC), GrowthLane.activeFor(CombatProfile.CLERIC));
    }

    @Test
    void hybridProfilesGetTwoActiveLanes() {
        assertEquals(EnumSet.of(GrowthLane.ALL, GrowthLane.MELEE, GrowthLane.RANGED), GrowthLane.activeFor(CombatProfile.ADAPTIVE));
        assertEquals(EnumSet.of(GrowthLane.ALL, GrowthLane.MELEE, GrowthLane.RANGED), GrowthLane.activeFor(CombatProfile.MELEE_FIRST));
        assertEquals(EnumSet.of(GrowthLane.ALL, GrowthLane.MELEE, GrowthLane.MAGIC), GrowthLane.activeFor(CombatProfile.PALADIN));
        assertEquals(EnumSet.of(GrowthLane.ALL, GrowthLane.MELEE, GrowthLane.MAGIC), GrowthLane.activeFor(CombatProfile.MYSTIC_KNIGHT));
    }

    @Test
    void theSharedLaneIsAlwaysActive() {
        for (CombatProfile profile : CombatProfile.values()) {
            Set<GrowthLane> active = GrowthLane.activeFor(profile);
            assertTrue(active.contains(GrowthLane.ALL), profile + " lost the shared lane");
            assertTrue(active.size() >= 2, profile + " has no fighting lane");
        }
    }

    @Test
    void laneNamesRoundTripThroughJson() {
        for (GrowthLane lane : GrowthLane.values()) {
            assertEquals(Optional.of(lane), GrowthLane.fromJsonName(lane.jsonName()));
        }
        assertEquals(Optional.empty(), GrowthLane.fromJsonName("hunt"));
    }
}
