package com.dorosz.dropzone.ai.mining;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class AdventureOreFinder {
    private static final int MAX_CANDIDATES = 48;
    private static final int MAX_REACHABILITY_CHECKS = 4;
    private static final Direction[] FACES = Direction.values();

    record Errand(BlockPos ore, @Nullable BlockPos standAt) {}

    private AdventureOreFinder() {}

    static Optional<Errand> find(CompanionEntity companion, ServerLevel level, LivingEntity owner, int rangeBlocks) {
        List<BlockPos> candidates = collectCandidates(companion, level, owner, rangeBlocks);
        double leashBlocks = CompanionOpportunisticMiningGoal.leashBlocks(companion);
        return firstReachable(companion, level, candidates, pos -> findStandingSpot(companion, level, owner, pos, leashBlocks));
    }

    static Optional<Errand> findOrdered(CompanionEntity companion, ServerLevel level, LivingEntity owner) {
        CompanionMineOrder order = companion.mineOrder();
        order.forgetWhere(pos -> !OreBlocks.isOre(level.getBlockState(pos)));
        FailedTargetTracker failedTargets = companion.getMiningState().failedTargets();
        List<BlockPos> candidates = order.remaining().stream()
                .filter(pos -> !failedTargets.isRecentlyFailed(pos) && isWorthMining(companion, level, owner, pos, true))
                .collect(Collectors.toCollection(ArrayList::new));
        if (candidates.isEmpty()) {
            order.clear();
            return Optional.empty();
        }
        return firstReachable(companion, level, candidates, pos -> MiningStandingSpots.findReachableAnywhere(companion, level, pos));
    }

    private static Optional<Errand> firstReachable(
            CompanionEntity companion, ServerLevel level, List<BlockPos> candidates, Function<BlockPos, Optional<BlockPos>> standingSpotFor) {
        Vec3 eye = companion.getEyePosition();
        candidates.sort(Comparator.comparingDouble(pos -> eye.distanceToSqr(Vec3.atCenterOf(pos))));
        int reachabilityChecks = 0;
        for (BlockPos pos : candidates) {
            if (canMineFromHere(companion, level, pos)) {
                return Optional.of(new Errand(pos, null));
            }
            Optional<BlockPos> standAt = standingSpotFor.apply(pos);
            if (standAt.isPresent()) {
                return Optional.of(new Errand(pos, standAt.get()));
            }
            companion.getMiningState().failedTargets().recordFailure(pos);
            if (++reachabilityChecks >= MAX_REACHABILITY_CHECKS) {
                break;
            }
        }
        return Optional.empty();
    }

    static Optional<BlockPos> findStandingSpot(CompanionEntity companion, ServerLevel level, LivingEntity owner, BlockPos orePos, double leashBlocks) {
        return MiningStandingSpots.findReachable(
                companion, level, orePos, owner.blockPosition(), leashBlocks - 1.0D, MiningStandingSpots.NEARBY);
    }

    static boolean isWorthMining(CompanionEntity companion, ServerLevel level, LivingEntity owner, BlockPos pos) {
        return isWorthMining(companion, level, owner, pos, false);
    }

    static boolean isWorthMining(CompanionEntity companion, ServerLevel level, LivingEntity owner, BlockPos pos, boolean forced) {
        BlockState state = level.getBlockState(pos);
        if (!CompanionMiningController.isMinable(companion, state, forced)) {
            return false;
        }
        if (!companion.hasToolForDrops(PickaxeItem.class, state)) {
            return false;
        }
        if (!CompanionMiningController.isSafeToMine(level, pos)) {
            return false;
        }
        if (isFloorUnderFoot(pos, owner, companion)) {
            return false;
        }
        return !touchesFluidOrUnloadedChunk(level, pos) && !(level.getBlockState(pos.above()).getBlock() instanceof Fallable);
    }

    static boolean canMineFromHere(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        return canMineFrom(companion, level, companion.getEyePosition(), pos);
    }

    static boolean canMineFrom(CompanionEntity companion, ServerLevel level, Vec3 eye, BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos);
        if (eye.distanceToSqr(center) > CompanionMiningController.MINE_RANGE_SQR) {
            return false;
        }
        BlockHitResult hit = level.clip(new ClipContext(eye, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, companion));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    private static List<BlockPos> collectCandidates(CompanionEntity companion, ServerLevel level, LivingEntity owner, int rangeBlocks) {
        List<BlockPos> candidates = new ArrayList<>();
        BlockPos center = owner.blockPosition();
        int rangeSqr = rangeBlocks * rangeBlocks;
        FailedTargetTracker failedTargets = companion.getMiningState().failedTargets();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -rangeBlocks; dx <= rangeBlocks; dx++) {
            for (int dz = -rangeBlocks; dz <= rangeBlocks; dz++) {
                int horizontalSqr = dx * dx + dz * dz;
                if (horizontalSqr > rangeSqr || !level.hasChunkAt(cursor.set(center.getX() + dx, center.getY(), center.getZ() + dz))) {
                    continue;
                }
                for (int dy = -rangeBlocks; dy <= rangeBlocks; dy++) {
                    if (horizontalSqr + dy * dy > rangeSqr) {
                        continue;
                    }
                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (level.isOutsideBuildHeight(cursor) || !isWorthMining(companion, level, owner, cursor)) {
                        continue;
                    }
                    BlockPos pos = cursor.immutable();
                    if (failedTargets.isRecentlyFailed(pos)) {
                        continue;
                    }
                    candidates.add(pos);
                    if (candidates.size() >= MAX_CANDIDATES) {
                        return candidates;
                    }
                }
            }
        }
        return candidates;
    }

    private static boolean isFloorUnderFoot(BlockPos pos, LivingEntity owner, CompanionEntity companion) {
        return pos.equals(owner.blockPosition().below()) || pos.equals(companion.blockPosition().below());
    }

    private static boolean touchesFluidOrUnloadedChunk(ServerLevel level, BlockPos pos) {
        for (Direction face : FACES) {
            BlockPos neighbor = pos.relative(face);
            if (!level.hasChunkAt(neighbor) || !level.getFluidState(neighbor).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
