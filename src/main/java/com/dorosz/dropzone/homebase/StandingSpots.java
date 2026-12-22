package com.dorosz.dropzone.homebase;

import java.util.Optional;
import java.util.Set;

import com.dorosz.dropzone.ai.pathfinding.RailTracks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class StandingSpots {
    private StandingSpots() {}

    private static final Set<Block> WORKSTATIONS = Set.of(
            Blocks.CRAFTING_TABLE, Blocks.SMITHING_TABLE, Blocks.FLETCHING_TABLE, Blocks.CARTOGRAPHY_TABLE,
            Blocks.GRINDSTONE, Blocks.STONECUTTER, Blocks.LOOM
    );
    private static final int[] LEVEL_OFFSETS = {0, -1, 1};
    private static final int OFF_LEVEL_RANK = 1;
    private static final int DIAGONAL_RANK = 2;
    private static final int ON_A_TRACK_RANK = 4;
    private static final double SUPPORT_PROBE_DEPTH = 0.05D;

    public static boolean isStationOrContainer(BlockState state) {
        return state.hasBlockEntity() || state.is(BlockTags.ANVIL) || WORKSTATIONS.contains(state.getBlock());
    }

    public static boolean isStandingOnStation(Entity entity) {
        BlockPos support = BlockPos.containing(entity.getX(), entity.getBoundingBox().minY - SUPPORT_PROBE_DEPTH, entity.getZ());
        return isStationOrContainer(entity.level().getBlockState(support));
    }

    public static Optional<BlockPos> findBeside(Entity entity, BlockPos block) {
        Level level = entity.level();
        BlockPos best = null;
        int bestRank = Integer.MAX_VALUE;
        double bestDistSqr = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                boolean diagonal = dx != 0 && dz != 0;
                for (int dy : LEVEL_OFFSETS) {
                    BlockPos candidate = block.offset(dx, dy, dz);
                    if (!canStandAt(level, candidate)) {
                        continue;
                    }
                    int rank = (diagonal ? DIAGONAL_RANK : 0) + (dy != 0 ? OFF_LEVEL_RANK : 0)
                            + (RailTracks.isTrack(level, candidate) ? ON_A_TRACK_RANK : 0);
                    double distSqr = entity.distanceToSqr(Vec3.atBottomCenterOf(candidate));
                    if (rank < bestRank || (rank == bestRank && distSqr < bestDistSqr)) {
                        best = candidate;
                        bestRank = rank;
                        bestDistSqr = distSqr;
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    public static Vec3 approachTarget(Entity entity, BlockPos block) {
        return Vec3.atBottomCenterOf(findBeside(entity, block).orElse(block));
    }

    private static boolean canStandAt(Level level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState belowState = level.getBlockState(below);
        if (!belowState.isFaceSturdy(level, below, Direction.UP) || isStationOrContainer(belowState)) {
            return false;
        }
        return isPassable(level, pos) && isPassable(level, pos.above());
    }

    private static boolean isPassable(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }
}
