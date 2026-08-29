package com.dorosz.dropzone.client.debug;

import javax.annotation.Nullable;

import com.dorosz.dropzone.attachment.WorkSiteMarkerData;

import net.minecraft.core.BlockPos;

public final class MiningPatternPreviewState {
    private MiningPatternPreviewState() {}

    public record Snapshot(BlockPos markerPos, WorkSiteMarkerData.MiningRules rules) {}

    @Nullable
    private static volatile Snapshot active;

    public static void set(BlockPos markerPos, WorkSiteMarkerData.MiningRules rules) {
        active = new Snapshot(markerPos, rules);
    }

    public static void clear() {
        active = null;
    }

    public static boolean isActiveFor(BlockPos markerPos) {
        Snapshot snapshot = active;
        return snapshot != null && snapshot.markerPos().equals(markerPos);
    }

    @Nullable
    public static Snapshot active() {
        return active;
    }
}
