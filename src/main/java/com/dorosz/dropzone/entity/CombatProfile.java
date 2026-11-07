package com.dorosz.dropzone.entity;

public enum CombatProfile {

    MELEE,

    RANGED,

    ADAPTIVE,

    MELEE_FIRST,

    SPELLCASTER,

    CLERIC;

    public boolean castsSpells() {
        return this == SPELLCASTER || this == CLERIC;
    }
}
