package com.dorosz.dropzone;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DebugSettings {
    private DebugSettings() {}

    private static final Set<UUID> pathDebugViewers = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> miningDebugViewers = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> barkDebugViewers = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> kitingDebugViewers = ConcurrentHashMap.newKeySet();
    private static volatile boolean combatDebug = false;
    private static volatile boolean straightWalk = true;

    public static boolean isPathDebugEnabled(UUID playerId) {
        return pathDebugViewers.contains(playerId);
    }

    public static boolean togglePathDebug(UUID playerId) {
        if (!pathDebugViewers.add(playerId)) {
            pathDebugViewers.remove(playerId);
            return false;
        }
        return true;
    }

    public static boolean hasPathDebugViewers() {
        return !pathDebugViewers.isEmpty();
    }

    public static Set<UUID> pathDebugViewers() {
        return Set.copyOf(pathDebugViewers);
    }

    public static void disablePathDebug(UUID playerId) {
        pathDebugViewers.remove(playerId);
    }

    public static void clearPathDebugViewers() {
        pathDebugViewers.clear();
    }

    public static boolean isCombatDebugEnabled() {
        return combatDebug;
    }

    public static boolean toggleCombatDebug() {
        combatDebug = !combatDebug;
        return combatDebug;
    }

    public static boolean isStraightWalkEnabled() {
        return straightWalk;
    }

    public static boolean toggleStraightWalk() {
        straightWalk = !straightWalk;
        return straightWalk;
    }

    public static void setStraightWalkEnabled(boolean enabled) {
        straightWalk = enabled;
    }

    public static boolean isMiningDebugEnabled(UUID playerId) {
        return miningDebugViewers.contains(playerId);
    }

    public static boolean toggleMiningDebug(UUID playerId) {
        if (!miningDebugViewers.add(playerId)) {
            miningDebugViewers.remove(playerId);
            return false;
        }
        return true;
    }

    public static boolean hasMiningDebugViewers() {
        return !miningDebugViewers.isEmpty();
    }

    public static Set<UUID> miningDebugViewers() {
        return Set.copyOf(miningDebugViewers);
    }

    public static void disableMiningDebug(UUID playerId) {
        miningDebugViewers.remove(playerId);
    }

    public static void clearMiningDebugViewers() {
        miningDebugViewers.clear();
    }

    public static boolean isBarkDebugEnabled(UUID playerId) {
        return barkDebugViewers.contains(playerId);
    }

    public static boolean toggleBarkDebug(UUID playerId) {
        if (!barkDebugViewers.add(playerId)) {
            barkDebugViewers.remove(playerId);
            return false;
        }
        return true;
    }

    public static boolean hasBarkDebugViewers() {
        return !barkDebugViewers.isEmpty();
    }

    public static Set<UUID> barkDebugViewers() {
        return Set.copyOf(barkDebugViewers);
    }

    public static void disableBarkDebug(UUID playerId) {
        barkDebugViewers.remove(playerId);
    }

    public static void clearBarkDebugViewers() {
        barkDebugViewers.clear();
    }

    public static boolean isKitingDebugEnabled(UUID playerId) {
        return kitingDebugViewers.contains(playerId);
    }

    public static boolean toggleKitingDebug(UUID playerId) {
        if (!kitingDebugViewers.add(playerId)) {
            kitingDebugViewers.remove(playerId);
            return false;
        }
        return true;
    }

    public static boolean hasKitingDebugViewers() {
        return !kitingDebugViewers.isEmpty();
    }

    public static Set<UUID> kitingDebugViewers() {
        return Set.copyOf(kitingDebugViewers);
    }

    public static void disableKitingDebug(UUID playerId) {
        kitingDebugViewers.remove(playerId);
    }

    public static void clearKitingDebugViewers() {
        kitingDebugViewers.clear();
    }
}
