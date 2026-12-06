package com.dorosz.dropzone.worksite;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class FieldWater {
    public static final int HYDRATION_REACH = 4;

    private FieldWater() {}

    public static boolean ensureBeneathMarker(ServerLevel level, BlockPos markerPos) {
        BlockPos waterPos = markerPos.below();
        if (!level.hasChunkAt(waterPos)) {
            return false;
        }
        BlockState current = level.getBlockState(waterPos);
        if (current.getFluidState().is(FluidTags.WATER)) {
            return true;
        }
        if (!isSoftGround(current) || !holdsWaterInPlace(level, waterPos)) {
            return false;
        }
        level.setBlockAndUpdate(waterPos, Blocks.WATER.defaultBlockState());
        return true;
    }

    static boolean isSoftGround(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY);
    }

    private static boolean holdsWaterInPlace(ServerLevel level, BlockPos waterPos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos neighborPos = waterPos.relative(side);
            if (!level.hasChunkAt(neighborPos)) {
                return false;
            }
            BlockState neighbor = level.getBlockState(neighborPos);
            if (neighbor.isAir() || neighbor.is(BlockTags.REPLACEABLE)) {
                return false;
            }
        }
        return true;
    }
}
