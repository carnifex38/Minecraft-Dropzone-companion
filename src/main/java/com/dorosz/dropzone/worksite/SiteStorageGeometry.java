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

    public static List<BlockPos> containerPositions(Level level, WorkSiteMarkerBlockEntity site) {
        BlockPos center = site.getBlockPos();
        List<BlockPos> positions = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-RADIUS, -BELOW, -RADIUS), center.offset(RADIUS, ABOVE, RADIUS))) {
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
