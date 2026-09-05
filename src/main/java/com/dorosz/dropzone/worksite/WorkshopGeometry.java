package com.dorosz.dropzone.worksite;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public final class WorkshopGeometry {
    private WorkshopGeometry() {}

    public static final int RADIUS = 3;
    public static final int VERTICAL_SPAN = 2;

    public static TunnelGeometry.Bounds previewBounds(WorkSiteMarkerBlockEntity site) {
        BlockPos center = site.getBlockPos();
        return TunnelGeometry.Bounds.of(
                center.offset(-RADIUS, -VERTICAL_SPAN, -RADIUS),
                center.offset(RADIUS, VERTICAL_SPAN, RADIUS)
        );
    }

    public static Optional<BlockPos> findCraftingTable(Level level, WorkSiteMarkerBlockEntity site) {
        BlockPos center = site.getBlockPos();
        BlockPos best = null;
        double bestDistSqr = Double.MAX_VALUE;
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dy = -VERTICAL_SPAN; dy <= VERTICAL_SPAN; dy++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.isAreaLoaded(pos, 0) || !level.getBlockState(pos).is(Blocks.CRAFTING_TABLE)) {
                        continue;
                    }
                    double distSqr = pos.distSqr(center);
                    if (distSqr < bestDistSqr) {
                        best = pos.immutable();
                        bestDistSqr = distSqr;
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }
}
