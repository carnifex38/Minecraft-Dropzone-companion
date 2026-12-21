package com.dorosz.dropzone.client.debug;

import java.util.Set;

import net.minecraft.core.BlockPos;

public final class WorkSitePreviewState {
    private WorkSitePreviewState() {}

    private static final PreviewSwitches<BlockPos> SWITCHES = new PreviewSwitches<>();

    public static boolean isVisible(BlockPos pos) {
        return SWITCHES.isPreviewOn(pos);
    }

    public static boolean toggle(BlockPos pos) {
        return SWITCHES.togglePreview(pos);
    }

    public static boolean isReachVisible(BlockPos pos) {
        return SWITCHES.isChestReachSwitchOn(pos);
    }

    public static boolean toggleReach(BlockPos pos) {
        return SWITCHES.toggleChestReach(pos);
    }

    public static boolean showsChestReach(BlockPos pos) {
        return SWITCHES.showsChestReach(pos);
    }

    public static Set<BlockPos> visiblePositions() {
        return SWITCHES.previewKeys();
    }

    public static void clear() {
        SWITCHES.clear();
    }
}
