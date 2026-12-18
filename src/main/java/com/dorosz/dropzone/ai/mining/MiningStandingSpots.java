package com.dorosz.dropzone.ai.mining;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

final class MiningStandingSpots {
    private static final double EYE_RANGE_MARGIN = 0.75D;
    private static final double MAX_EYE_DISTANCE = CompanionMiningController.MINE_RANGE - EYE_RANGE_MARGIN;
    private static final double MAX_EYE_DISTANCE_SQR = MAX_EYE_DISTANCE * MAX_EYE_DISTANCE;
    private static final int SEARCH_REACH = (int) Math.ceil(MAX_EYE_DISTANCE);
    private static final int MAX_PROBED_SPOTS = 24;
    private static final double NO_LEASH = Double.POSITIVE_INFINITY;
    private static final int EXACT_CELL_ACCURACY = 0;
    private static final double ARRIVAL_DRIFT = 0.4D;
    private static final double[][] ARRIVAL_OFFSETS = {
            {0.0D, 0.0D},
            {ARRIVAL_DRIFT, ARRIVAL_DRIFT},
            {ARRIVAL_DRIFT, -ARRIVAL_DRIFT},
            {-ARRIVAL_DRIFT, ARRIVAL_DRIFT},
            {-ARRIVAL_DRIFT, -ARRIVAL_DRIFT}
    };

    record Probe(float range, int maxNodes) {}

    static final Probe NEARBY = new Probe(32.0F, 384);
    static final Probe FAR = new Probe(64.0F, 1024);

    private MiningStandingSpots() {}

    static Optional<BlockPos> findReachable(
            CompanionEntity companion, ServerLevel level, BlockPos orePos, BlockPos leashCenter, double leashBlocks, Probe probe) {
        List<BlockPos> spots = candidates(companion, level, orePos, leashCenter, leashBlocks);
        if (spots.isEmpty()) {
            return Optional.empty();
        }
        if (!companion.canProbePathNow()) {
            return Optional.of(spots.get(0));
        }
        Path path = reachingPath(companion, new HashSet<>(spots), probe);
        return path == null ? Optional.empty() : Optional.of(path.getTarget());
    }

    static Optional<BlockPos> findReachableAnywhere(CompanionEntity companion, ServerLevel level, BlockPos orePos) {
        return findReachable(companion, level, orePos, orePos, NO_LEASH, FAR);
    }

    @Nullable
    static Path pathTo(CompanionEntity companion, BlockPos spot, Probe probe) {
        return reachingPath(companion, Set.of(spot), probe);
    }

    @Nullable
    private static Path reachingPath(CompanionEntity companion, Set<BlockPos> targets, Probe probe) {
        Path path = companion.probePath(targets, EXACT_CELL_ACCURACY, probe.range(), probe.maxNodes());
        return path != null && path.canReach() ? path : null;
    }

    static List<BlockPos> candidates(CompanionEntity companion, ServerLevel level, BlockPos orePos, BlockPos leashCenter, double leashBlocks) {
        Vec3 oreCenter = Vec3.atCenterOf(orePos);
        double eyeHeight = companion.getEyeHeight();
        double leashSqr = leashBlocks * leashBlocks;
        List<BlockPos> spots = new ArrayList<>();
        BlockPos.MutableBlockPos feet = new BlockPos.MutableBlockPos();
        for (int dx = -SEARCH_REACH; dx <= SEARCH_REACH; dx++) {
            for (int dz = -SEARCH_REACH; dz <= SEARCH_REACH; dz++) {
                for (int dy = -SEARCH_REACH; dy <= SEARCH_REACH; dy++) {
                    feet.set(orePos.getX() + dx, orePos.getY() + dy, orePos.getZ() + dz);
                    if (leashCenter.distSqr(feet) > leashSqr) {
                        continue;
                    }
                    Vec3 eye = new Vec3(feet.getX() + 0.5D, feet.getY() + eyeHeight, feet.getZ() + 0.5D);
                    if (eye.distanceToSqr(oreCenter) > MAX_EYE_DISTANCE_SQR
                            || level.isOutsideBuildHeight(feet)
                            || !level.hasChunkAt(feet)
                            || !isStandable(level, feet, orePos)
                            || !hasSteadySight(companion, level, eye, orePos)) {
                        continue;
                    }
                    spots.add(feet.immutable());
                }
            }
        }
        Vec3 companionPosition = companion.position();
        spots.sort(Comparator.comparingDouble(spot -> companionPosition.distanceToSqr(Vec3.atBottomCenterOf(spot))));
        return spots.size() > MAX_PROBED_SPOTS ? new ArrayList<>(spots.subList(0, MAX_PROBED_SPOTS)) : spots;
    }

    private static boolean hasSteadySight(CompanionEntity companion, ServerLevel level, Vec3 centeredEye, BlockPos orePos) {
        for (double[] offset : ARRIVAL_OFFSETS) {
            Vec3 eye = centeredEye.add(offset[0], 0.0D, offset[1]);
            if (!AdventureOreFinder.canMineFrom(companion, level, eye, orePos)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isStandable(ServerLevel level, BlockPos feet, BlockPos orePos) {
        BlockPos floor = feet.below();
        if (floor.equals(orePos) || !level.hasChunkAt(floor)) {
            return false;
        }
        BlockState floorState = level.getBlockState(floor);
        return isOpenToStand(level, feet)
                && isOpenToStand(level, feet.above())
                && floorState.getFluidState().isEmpty()
                && !floorState.getCollisionShape(level, floor).isEmpty();
    }

    private static boolean isOpenToStand(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }
}
