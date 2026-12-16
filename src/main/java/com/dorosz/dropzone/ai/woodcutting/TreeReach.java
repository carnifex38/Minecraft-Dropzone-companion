package com.dorosz.dropzone.ai.woodcutting;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

final class TreeReach {
    private TreeReach() {}

    static final double LEAF_REACH = 7.0D;
    static final double LEAF_REACH_SQR = LEAF_REACH * LEAF_REACH;
    private static final int MAX_PROBE_TARGETS = 32;

    static Optional<BlockPos> reachableLog(CompanionEntity companion, Level level, List<BlockPos> logs) {
        BlockPos withinEyeReach = nearestToEye(companion.getEyePosition(), logs);
        if (withinEyeReach != null) {
            return Optional.of(withinEyeReach);
        }
        if (!companion.canProbePathNow()) {
            return nearestToFeet(companion.blockPosition(), logs);
        }
        Set<BlockPos> targets = new HashSet<>(logs.subList(0, Math.min(logs.size(), MAX_PROBE_TARGETS)));
        Path path = companion.probePath(targets, 1, CompanionEntity.WORK_PROBE_RANGE, CompanionEntity.WORK_PROBE_NODES);
        if (path == null || path.getNodeCount() == 0) {
            return Optional.empty();
        }
        if (path.canReach() && targets.contains(path.getTarget())) {
            return Optional.of(path.getTarget());
        }
        BlockPos standingAt = path.getNode(path.getNodeCount() - 1).asBlockPos();
        Optional<BlockPos> withinBlockReach = nearestToFeet(standingAt, logs).filter(
                log -> log.distSqr(standingAt) <= CompanionWoodCuttingController.CHOP_RANGE_SQR
        );
        if (withinBlockReach.isPresent()) {
            return withinBlockReach;
        }
        return nearestSeenThroughLeaves(companion, level, standingAt, logs);
    }

    static boolean canChopThroughLeaves(Level level, Vec3 eye, BlockPos log) {
        Vec3 center = Vec3.atCenterOf(log);
        return eye.distanceToSqr(center) <= LEAF_REACH_SQR && seesThroughLeaves(level, eye, center);
    }

    private static Optional<BlockPos> nearestSeenThroughLeaves(CompanionEntity companion, Level level, BlockPos standingAt, List<BlockPos> logs) {
        Vec3 eye = new Vec3(standingAt.getX() + 0.5D, standingAt.getY() + companion.getEyeHeight(), standingAt.getZ() + 0.5D);
        BlockPos best = null;
        double bestDistanceSqr = LEAF_REACH_SQR;
        for (BlockPos log : logs) {
            Vec3 center = Vec3.atCenterOf(log);
            double distanceSqr = eye.distanceToSqr(center);
            if (distanceSqr < bestDistanceSqr && seesThroughLeaves(level, eye, center)) {
                best = log;
                bestDistanceSqr = distanceSqr;
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean seesThroughLeaves(Level level, Vec3 eye, Vec3 logCenter) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        return LeafSightLine.isClear(
                eye.x, eye.y, eye.z, logCenter.x, logCenter.y, logCenter.z,
                (x, y, z) -> blocksSightPastLeaves(level, cursor.set(x, y, z))
        );
    }

    private static boolean blocksSightPastLeaves(Level level, BlockPos.MutableBlockPos pos) {
        if (!level.isAreaLoaded(pos, 0)) {
            return true;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) {
            return false;
        }
        return !state.getCollisionShape(level, pos).isEmpty();
    }

    @Nullable
    private static BlockPos nearestToEye(Vec3 eye, List<BlockPos> logs) {
        BlockPos best = null;
        double bestDistanceSqr = CompanionWoodCuttingController.CHOP_RANGE_SQR;
        for (BlockPos log : logs) {
            double distanceSqr = eye.distanceToSqr(Vec3.atCenterOf(log));
            if (distanceSqr <= bestDistanceSqr) {
                best = log;
                bestDistanceSqr = distanceSqr;
            }
        }
        return best;
    }

    private static Optional<BlockPos> nearestToFeet(BlockPos standingAt, List<BlockPos> logs) {
        BlockPos best = null;
        double bestDistanceSqr = Double.MAX_VALUE;
        for (BlockPos log : logs) {
            double distanceSqr = log.distSqr(standingAt);
            if (distanceSqr < bestDistanceSqr) {
                best = log;
                bestDistanceSqr = distanceSqr;
            }
        }
        return Optional.ofNullable(best);
    }
}
