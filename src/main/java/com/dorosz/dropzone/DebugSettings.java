package com.dorosz.dropzone;

public final class DebugSettings {
    private DebugSettings() {}

    private static volatile boolean pathDebug = false;
    private static volatile boolean combatDebug = false;

    public static boolean isPathDebugEnabled() {
        return pathDebug;
    }

    public static boolean togglePathDebug() {
        pathDebug = !pathDebug;
        return pathDebug;
    }

    public static boolean isCombatDebugEnabled() {
        return combatDebug;
    }

    public static boolean toggleCombatDebug() {
        combatDebug = !combatDebug;
        return combatDebug;
    }
}
