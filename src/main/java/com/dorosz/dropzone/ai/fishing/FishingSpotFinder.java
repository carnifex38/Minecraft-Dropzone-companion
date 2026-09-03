package com.dorosz.dropzone.ai.fishing;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public final class FishingSpotFinder {
    private FishingSpotFinder() {}

    private static final int VERTICAL_SPAN = 2;
    private static final int SHORE_VERTICAL_SPAN = 1;
    private static final int MIN_SHORE_DISTANCE = 3;
    private static final long MIN_SHORE_DISTANCE_SQR = (long) MIN_SHORE_DISTANCE * MIN_SHORE_DISTANCE;

    @Nullable
    public static BlockPos findSpot(Level level, BlockPos origin, int radius) {
        BlockPos best = null;
        long bestDistSqr = Long.MAX_VALUE;
        long radiusSqr = (long) radius * radius;

        for (int dy = -VERTICAL_SPAN; dy <= VERTICAL_SPAN; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    long horizontalDistSqr = (long) dx * dx + (long) dz * dz;
                    if (horizontalDistSqr > radiusSqr) {
                        continue;
                    }
                    BlockPos candidate = origin.offset(dx, dy, dz);
                    if (!level.isLoaded(candidate) || !isValidSpotCenter(level, candidate)) {
                        continue;
                    }
                    long totalDistSqr = horizontalDistSqr + (long) dy * dy;
                    if (best == null || totalDistSqr < bestDistSqr) {
                        best = candidate.immutable();
                        bestDistSqr = totalDistSqr;
                    }
                }
            }
        }
        return best;
    }

    public static boolean isValidSpotCenter(Level level, BlockPos center) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!isOpenWaterColumn(level, center.offset(dx, 0, dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isOpenWaterColumn(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        FluidState fluid = state.getFluidState();
        if (!fluid.is(FluidTags.WATER) || !fluid.isSource()) {
            return false;
        }
        if (!state.getCollisionShape(level, pos).isEmpty()) {
            return false;
        }
        return level.getBlockState(pos.above()).isAir();
    }

    @Nullable
    public static BlockPos findShorePosition(Level level, BlockPos spot, int radius) {
        BlockPos best = null;
        long bestDistSqr = Long.MAX_VALUE;
        long radiusSqr = (long) radius * radius;

        for (int dy = -SHORE_VERTICAL_SPAN; dy <= SHORE_VERTICAL_SPAN; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    long horizontalDistSqr = (long) dx * dx + (long) dz * dz;
                    if (horizontalDistSqr < MIN_SHORE_DISTANCE_SQR || horizontalDistSqr > radiusSqr) {
                        continue;
                    }
                    BlockPos candidate = spot.offset(dx, dy, dz);
                    if (!level.isLoaded(candidate) || !isWalkableDryGround(level, candidate)) {
                        continue;
                    }
                    long totalDistSqr = horizontalDistSqr + (long) dy * dy;
                    if (best == null || totalDistSqr < bestDistSqr) {
                        best = candidate.immutable();
                        bestDistSqr = totalDistSqr;
                    }
                }
            }
        }
        return best;
    }

    public static boolean isShorePosition(Level level, BlockPos pos) {
        return isWalkableDryGround(level, pos);
    }

    private static boolean isWalkableDryGround(Level level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState belowState = level.getBlockState(below);
        if (!belowState.getFluidState().isEmpty() || belowState.getCollisionShape(level, below).isEmpty()) {
            return false;
        }
        return isPassable(level, pos) && isPassable(level, pos.above());
    }

    private static boolean isPassable(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }
}
