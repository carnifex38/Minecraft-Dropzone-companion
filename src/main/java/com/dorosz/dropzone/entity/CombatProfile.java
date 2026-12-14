package com.dorosz.dropzone.entity;

public enum CombatProfile {

    MELEE,

    RANGED,

    ADAPTIVE,

    MELEE_FIRST,

    SPELLCASTER,

    CLERIC,

    RANGER,

    PALADIN,

    MYSTIC_KNIGHT;

    public boolean castsSpells() {
        return this == SPELLCASTER || this == CLERIC || this == PALADIN || this == MYSTIC_KNIGHT;
    }

    public boolean castsFromDistance() {
        return this == SPELLCASTER || this == CLERIC;
    }

    public boolean castsAtMeleeRange() {
        return this == PALADIN || this == MYSTIC_KNIGHT;
    }

    public boolean healsAllies() {
        return this == CLERIC || this == PALADIN;
    }

    public boolean buffsWhenFightsStart() {
        return this == CLERIC || this == PALADIN || this == MYSTIC_KNIGHT;
    }

    public boolean fightsFromRange() {
        return this == RANGED || this == RANGER;
    }

    public boolean allowsBow() {
        return this != MELEE && this != PALADIN && this != MYSTIC_KNIGHT;
    }
}
