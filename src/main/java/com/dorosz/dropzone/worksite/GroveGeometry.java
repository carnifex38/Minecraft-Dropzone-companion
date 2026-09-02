package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class GroveGeometry {
    private GroveGeometry() {}

    public static Direction forward(WorkSiteMarkerBlockEntity site) {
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

    public static List<BlockPos> footprintColumns(WorkSiteMarkerBlockEntity site) {
        Direction forward = forward(site);
        Direction side = side(site);
        BlockPos origin = origin(site);
        int leftSpan = leftSpan(site);
        int rightSpan = rightSpan(site);

        List<BlockPos> columns = new ArrayList<>();
        for (int f = 0; f < site.groveLength(); f++) {
            for (int s = -leftSpan; s <= rightSpan; s++) {
                columns.add(origin.relative(forward, f).relative(side, s));
            }
        }
        return columns;
    }

    public static TunnelGeometry.Bounds previewBounds(WorkSiteMarkerBlockEntity site) {
        Direction forward = forward(site);
        Direction side = side(site);
        BlockPos origin = origin(site);

        BlockPos corner1 = origin.relative(side, -leftSpan(site));
        BlockPos corner2 = origin.relative(side, rightSpan(site)).relative(forward, site.groveLength() - 1);

        return TunnelGeometry.Bounds.of(corner1, corner2);
    }

    public static boolean isTreeBase(Level level, BlockPos pos) {
        if (!level.isAreaLoaded(pos, 0) || !isLog(level.getBlockState(pos))) {
            return false;
        }
        BlockPos below = pos.below();
        return level.isAreaLoaded(below, 0) && !isLog(level.getBlockState(below));
    }

    private static boolean isLog(BlockState state) {
        return !state.isAir() && state.is(BlockTags.LOGS);
    }

    private static int leftSpan(WorkSiteMarkerBlockEntity site) {
        return site.groveWidth() / 2;
    }

    private static int rightSpan(WorkSiteMarkerBlockEntity site) {
        return site.groveWidth() - 1 - leftSpan(site);
    }
}
