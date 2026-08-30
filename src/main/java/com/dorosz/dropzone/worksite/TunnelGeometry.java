package com.dorosz.dropzone.worksite;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class TunnelGeometry {
    private TunnelGeometry() {}

    public record Bounds(BlockPos min, BlockPos max) {}

    public static Direction forward(WorkSiteMarkerBlockEntity site) {
        // FACING follows furnace convention and points back at the placer, not into the
        // wall they were looking at - the dig direction is the opposite of that.
        return site.getBlockState().getValue(WorkSiteMarkerBlock.FACING).getOpposite();
    }

    public static Direction side(WorkSiteMarkerBlockEntity site) {
        return forward(site).getClockWise();
    }

    public static BlockPos origin(WorkSiteMarkerBlockEntity site) {
        Direction forward = forward(site);
        Direction side = forward.getClockWise();
        return site.getBlockPos()
                .relative(forward, site.offsetForward())
                .relative(side, site.offsetSide())
                .above(site.offsetVertical());
    }

    public static Bounds compute(WorkSiteMarkerBlockEntity site) {
        Direction forward = forward(site);
        Direction side = forward.getClockWise();
        BlockPos origin = origin(site);

        int leftSpan = site.width() / 2;
        int rightSpan = site.width() - 1 - leftSpan;

        BlockPos corner1 = origin.relative(side, -leftSpan);
        BlockPos corner2 = origin.relative(side, rightSpan)
                .relative(forward, site.length() - 1)
                .above(site.height() - 1);

        int minX = Math.min(corner1.getX(), corner2.getX());
        int minY = Math.min(corner1.getY(), corner2.getY());
        int minZ = Math.min(corner1.getZ(), corner2.getZ());
        int maxX = Math.max(corner1.getX(), corner2.getX());
        int maxY = Math.max(corner1.getY(), corner2.getY());
        int maxZ = Math.max(corner1.getZ(), corner2.getZ());

        return new Bounds(new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ));
    }
}
