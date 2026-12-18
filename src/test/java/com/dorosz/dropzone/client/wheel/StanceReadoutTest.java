package com.dorosz.dropzone.client.wheel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.entity.CombatStance;

class StanceReadoutTest {
    @Test
    void nobodyCommandedReadsNothing() {
        StanceReadout readout = StanceReadout.of(List.of());
        assertEquals(StanceReadout.Kind.NONE, readout.kind());
        assertNull(readout.stance());
    }

    @Test
    void oneCompanionReadsItsOwnStance() {
        for (CombatStance stance : CombatStance.values()) {
            StanceReadout readout = StanceReadout.of(List.of(stance));
            assertEquals(StanceReadout.Kind.SHARED, readout.kind());
            assertEquals(stance, readout.stance());
        }
    }

    @Test
    void severalCompanionsOnTheSameStanceReadThatStance() {
        StanceReadout readout = StanceReadout.of(List.of(CombatStance.AGGRESSIVE, CombatStance.AGGRESSIVE, CombatStance.AGGRESSIVE));
        assertEquals(StanceReadout.Kind.SHARED, readout.kind());
        assertEquals(CombatStance.AGGRESSIVE, readout.stance());
    }

    @Test
    void companionsOnDifferentStancesReadMixWhicheverOrderTheyComeIn() {
        assertEquals(StanceReadout.Kind.MIXED, StanceReadout.of(List.of(CombatStance.PASSIVE, CombatStance.REACTIVE)).kind());
        assertEquals(StanceReadout.Kind.MIXED, StanceReadout.of(List.of(CombatStance.REACTIVE, CombatStance.PASSIVE)).kind());
        assertEquals(StanceReadout.Kind.MIXED,
                StanceReadout.of(List.of(CombatStance.DEFENSIVE, CombatStance.DEFENSIVE, CombatStance.AGGRESSIVE)).kind());
        assertNull(StanceReadout.of(List.of(CombatStance.PASSIVE, CombatStance.REACTIVE)).stance());
    }
}
