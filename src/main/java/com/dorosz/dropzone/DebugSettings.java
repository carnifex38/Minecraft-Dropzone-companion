package com.dorosz.dropzone;

/**
 * Simple in-memory dev/debug toggles, controlled via /dropzone commands. Not persisted -
 * resets on server restart. Room to grow: goal-selector debug text, combat range overlays, etc.
 * can hang additional flags here later.
 */
public final class DebugSettings {
    private DebugSettings() {}

    private static volatile boolean pathDebug = false;
    private static volatile boolean combatDebug = false;

    public static boolean isPathDebugEnabled() {
        return pathDebug;
    }

    /** @return the new state */
    public static boolean togglePathDebug() {
        pathDebug = !pathDebug;
        return pathDebug;
    }

    public static boolean isCombatDebugEnabled() {
        return combatDebug;
    }

    /** @return the new state */
    public static boolean toggleCombatDebug() {
        combatDebug = !combatDebug;
        return combatDebug;
    }
}
