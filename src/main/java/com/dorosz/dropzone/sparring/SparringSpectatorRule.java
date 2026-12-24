package com.dorosz.dropzone.sparring;

public enum SparringSpectatorRule {
    NATURAL,
    OFF,
    EVERYONE;

    public static final SparringSpectatorRule DEFAULT = NATURAL;

    public boolean callsAnyone() {
        return this != OFF;
    }

    public boolean calls(boolean nearTheArena, boolean idle, boolean belongsToThisBase, boolean ableToCome) {
        return switch (this) {
            case OFF -> false;
            case NATURAL -> nearTheArena && idle;
            case EVERYONE -> ableToCome && (nearTheArena || belongsToThisBase);
        };
    }

    public SparringSpectatorRule next() {
        return values()[(this.ordinal() + 1) % values().length];
    }

    public static boolean isAllowed(int index) {
        return index >= 0 && index < values().length;
    }

    public static SparringSpectatorRule byIndex(int index) {
        return isAllowed(index) ? values()[index] : DEFAULT;
    }

    public static SparringSpectatorRule byName(String name) {
        for (SparringSpectatorRule rule : values()) {
            if (rule.name().equals(name)) {
                return rule;
            }
        }
        return DEFAULT;
    }
}
