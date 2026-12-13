package com.dorosz.dropzone.entity;

public enum CombatProfile {

    MELEE,

    RANGED,

    ADAPTIVE,

    MELEE_FIRST,

    SPELLCASTER,

    CLERIC,

    RANGER;

    public boolean castsSpells() {
        return this == SPELLCASTER || this == CLERIC;
    }

    public boolean fightsFromRange() {
        return this == RANGED || this == RANGER;
    }
}
