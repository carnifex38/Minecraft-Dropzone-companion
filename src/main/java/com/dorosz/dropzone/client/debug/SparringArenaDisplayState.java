package com.dorosz.dropzone.client.debug;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;

public final class SparringArenaDisplayState {
    private SparringArenaDisplayState() {}

    private static final Set<BlockPos> shown = ConcurrentHashMap.newKeySet();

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
    }

    public static void clear() {
        shown.clear();
    }
}
