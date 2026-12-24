package com.dorosz.dropzone.client.debug;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;

public final class SparringArenaDisplayState {
    private SparringArenaDisplayState() {}

    private static final Set<BlockPos> shown = ConcurrentHashMap.newKeySet();
    private static volatile BlockPos bellWhoseArenaIsBeingMoved;

    public static void beginMovingTheArenaOf(BlockPos bell) {
        bellWhoseArenaIsBeingMoved = bell.immutable();
        shown.add(bellWhoseArenaIsBeingMoved);
    }

    public static Optional<BlockPos> bellWhoseArenaIsBeingMoved() {
        return Optional.ofNullable(bellWhoseArenaIsBeingMoved);
    }

    public static void stopMovingTheArena() {
        bellWhoseArenaIsBeingMoved = null;
    }

    public static boolean isShown(BlockPos bell) {
        return shown.contains(bell);
    }

    public static boolean toggle(BlockPos bell) {
        BlockPos key = bell.immutable();
        if (!shown.add(key)) {
            shown.remove(key);
            return false;
        }
        return true;
    }

    public static Set<BlockPos> shownBells() {
        return Collections.unmodifiableSet(shown);
    }

    public static void remove(BlockPos bell) {
        shown.remove(bell);
        if (bell.equals(bellWhoseArenaIsBeingMoved)) {
            bellWhoseArenaIsBeingMoved = null;
        }
    }

    public static void clear() {
        shown.clear();
        bellWhoseArenaIsBeingMoved = null;
    }
}
