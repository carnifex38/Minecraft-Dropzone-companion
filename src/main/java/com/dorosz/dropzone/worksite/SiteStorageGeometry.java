package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class SiteStorageGeometry {
    private SiteStorageGeometry() {}

    public static final int RADIUS = 4;
    public static final int BELOW = 1;
    public static final int ABOVE = 2;

    public static TunnelGeometry.Bounds bounds(WorkSiteMarkerBlockEntity site) {
        BlockPos center = site.getBlockPos();
        return TunnelGeometry.Bounds.of(center.offset(-RADIUS, -BELOW, -RADIUS), center.offset(RADIUS, ABOVE, RADIUS));
    }

    public static List<BlockPos> containerPositions(Level level, WorkSiteMarkerBlockEntity site) {
        TunnelGeometry.Bounds bounds = bounds(site);
        List<BlockPos> positions = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(bounds.min(), bounds.max())) {
            if (!level.isAreaLoaded(pos, 0)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (StorehouseGeometry.isStorageBlock(state) && !StorehouseGeometry.isSecondaryChestHalf(state)) {
                positions.add(pos.immutable());
            }
        }
        return positions;
    }
}
