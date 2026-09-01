package com.dorosz.dropzone.client.debug;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;

public final class WorkSitePreviewState {
    private WorkSitePreviewState() {}

    private static final Set<BlockPos> visible = ConcurrentHashMap.newKeySet();

    public static boolean isVisible(BlockPos pos) {
        return visible.contains(pos);
    }

    public static boolean toggle(BlockPos pos) {
        if (!visible.add(pos)) {
            visible.remove(pos);
            return false;
        }
        return true;
    }

    public static Set<BlockPos> visiblePositions() {
        return Collections.unmodifiableSet(visible);
    }

    public static void remove(BlockPos pos) {
        visible.remove(pos);
    }

    public static void clear() {
        visible.clear();
    }
}
