package com.dorosz.dropzone.entity;

public enum CombatStance {

    PASSIVE,

    DEFENSIVE,

    REACTIVE,

    AGGRESSIVE;

    public CombatStance next() {
        CombatStance[] stances = values();
        return stances[(this.ordinal() + 1) % stances.length];
    }
}
