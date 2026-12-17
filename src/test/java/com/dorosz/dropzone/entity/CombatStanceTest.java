package com.dorosz.dropzone.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CombatStanceTest {
    @Test
    void nextStepsFromPassiveToAggressiveAndWrapsBackToPassive() {
        assertEquals(CombatStance.DEFENSIVE, CombatStance.PASSIVE.next());
        assertEquals(CombatStance.REACTIVE, CombatStance.DEFENSIVE.next());
        assertEquals(CombatStance.AGGRESSIVE, CombatStance.REACTIVE.next());
        assertEquals(CombatStance.PASSIVE, CombatStance.AGGRESSIVE.next());
    }

    @Test
    void steppingOncePerStanceComesBackToTheStart() {
        CombatStance stance = CombatStance.REACTIVE;
        for (int step = 0; step < CombatStance.values().length; step++) {
            stance = stance.next();
        }
        assertEquals(CombatStance.REACTIVE, stance);
    }
}
