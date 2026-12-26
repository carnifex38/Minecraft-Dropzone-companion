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
    private static final int[] FAR_LEVEL_OFFSETS = {-2, 2, -3, 3, -4, -5};
    public static final double BESIDE_DISTANCE = 1.75D;
    private static final double BESIDE_DISTANCE_SQR = BESIDE_DISTANCE * BESIDE_DISTANCE;
    public static final double PLAYER_BLOCK_REACH = 4.5D;
    private static final double PLAYER_BLOCK_REACH_SQR = PLAYER_BLOCK_REACH * PLAYER_BLOCK_REACH;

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

    public static Optional<BlockPos> findWithinReach(Entity entity, BlockPos block) {
        Optional<BlockPos> beside = findBeside(entity, block);
        if (beside.isPresent()) {
            return beside;
        }
        Level level = entity.level();
        BlockPos best = null;
        int bestRank = Integer.MAX_VALUE;
        double bestDistSqr = Double.MAX_VALUE;
        for (int dy : FAR_LEVEL_OFFSETS) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos candidate = block.offset(dx, dy, dz);
                    if (!canStandAt(level, candidate) || !reachesFrom(level, Vec3.atBottomCenterOf(candidate), entity.getEyeHeight(), block)) {
                        continue;
                    }
                    int rank = Math.abs(dy) * DIAGONAL_RANK * 2 + (dx != 0 && dz != 0 ? DIAGONAL_RANK : 0);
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

    public static Vec3 reachTarget(Entity entity, BlockPos block) {
        return Vec3.atBottomCenterOf(findWithinReach(entity, block).orElse(block));
    }

    public static boolean canReach(Entity entity, BlockPos block) {
        if (entity.distanceToSqr(Vec3.atBottomCenterOf(block)) <= BESIDE_DISTANCE_SQR) {
            return true;
        }
        return reachesFrom(entity.level(), entity.position(), entity.getEyeHeight(), block);
    }

    private static boolean reachesFrom(Level level, Vec3 feet, double eyeHeight, BlockPos block) {
        Vec3 centre = Vec3.atCenterOf(block);
        double dx = centre.x - feet.x;
        double dz = centre.z - feet.z;
        if (dx * dx + dz * dz > BESIDE_DISTANCE_SQR) {
            return false;
        }
        double dy = centre.y - (feet.y + eyeHeight);
        if (dx * dx + dy * dy + dz * dz > PLAYER_BLOCK_REACH_SQR) {
            return false;
        }
        BlockPos standing = BlockPos.containing(feet);
        if (block.getY() > standing.getY()) {
            return isOpenColumn(level, standing.getX(), standing.getZ(), standing.getY() + 2, block.getY());
        }
        return isOpenColumn(level, block.getX(), block.getZ(), block.getY() + 1, standing.getY() + 1);
    }

    private static boolean isOpenColumn(Level level, int x, int z, int fromY, int toY) {
        for (int y = fromY; y <= toY; y++) {
            if (!isPassable(level, new BlockPos(x, y, z))) {
                return false;
            }
        }
        return true;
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
