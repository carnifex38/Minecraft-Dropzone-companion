package com.dorosz.dropzone.homebase;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.hazard.DangerZones;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class HomePositioning {

    private static final int HORIZONTAL_SEARCH_RADIUS = 4;
    private static final int VERTICAL_SEARCH_RADIUS = 4;
    private static final int NEAREST_BESIDE = 2;
    private static final int FARTHEST_BESIDE = 3;
    private static final int[] RISES_BESIDE = {0, 1, -1};

    public record StandingSpot(BlockPos cell, Vec3 position) {}

    private HomePositioning() {}

    public static Optional<StandingSpot> resolveSafeStandingSpot(Level level, CompanionEntity companion, BlockPos near) {
        for (BlockPos origin : DangerZones.landingOriginsNear(level, near.immutable())) {
            Optional<StandingSpot> spot = standingSpotAround(level, companion, origin);
            if (spot.isPresent()) {
                return spot;
            }
        }
        return Optional.empty();
    }

    public static Optional<StandingSpot> standingSpotBeside(Level level, CompanionEntity companion, BlockPos beside) {
        List<BlockPos> cells = new ArrayList<>();
        for (int dx = -FARTHEST_BESIDE; dx <= FARTHEST_BESIDE; dx++) {
            for (int dz = -FARTHEST_BESIDE; dz <= FARTHEST_BESIDE; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) >= NEAREST_BESIDE) {
                    cells.add(beside.offset(dx, 0, dz));
                }
            }
        }
        Vec3 from = companion.position();
        cells.sort(Comparator
                .comparingDouble((BlockPos cell) -> Vec3.atBottomCenterOf(cell).distanceToSqr(from))
                .thenComparingLong(BlockPos::asLong));
        for (BlockPos cell : cells) {
            for (int rise : RISES_BESIDE) {
                StandingSpot spot = standingSpotIn(level, companion, cell.above(rise));
                if (spot != null) {
                    return Optional.of(spot);
                }
            }
        }
        return resolveSafeStandingSpot(level, companion, beside);
    }

    private static Optional<StandingSpot> standingSpotAround(Level level, CompanionEntity companion, BlockPos origin) {
        StandingSpot atOrigin = standingSpotIn(level, companion, origin);
        if (atOrigin != null) {
            return Optional.of(atOrigin);
        }
        return nearestStandingSpotThroughOpenSpace(level, companion, origin);
    }

    private static Optional<StandingSpot> nearestStandingSpotThroughOpenSpace(Level level, CompanionEntity companion, BlockPos origin) {
        List<BlockPos> openCells = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        seen.add(origin);
        frontier.add(origin);
        while (!frontier.isEmpty()) {
            BlockPos cell = frontier.poll();
            openCells.add(cell);
            for (Direction direction : Direction.values()) {
                BlockPos next = cell.relative(direction);
                if (isWithinSearchBox(origin, next) && seen.add(next) && isOpenToWalkThrough(level, next)) {
                    frontier.add(next);
                }
            }
        }
        Vec3 originCenter = Vec3.atCenterOf(origin);
        openCells.sort(Comparator
                .comparingDouble((BlockPos cell) -> Vec3.atCenterOf(cell).distanceToSqr(originCenter))
                .thenComparingInt(cell -> Math.abs(cell.getY() - origin.getY()))
                .thenComparingLong(BlockPos::asLong));
        for (BlockPos cell : openCells) {
            StandingSpot spot = standingSpotIn(level, companion, cell);
            if (spot != null) {
                return Optional.of(spot);
            }
        }
        return Optional.empty();
    }

    private static boolean isWithinSearchBox(BlockPos origin, BlockPos cell) {
        return Math.abs(cell.getX() - origin.getX()) <= HORIZONTAL_SEARCH_RADIUS
                && Math.abs(cell.getZ() - origin.getZ()) <= HORIZONTAL_SEARCH_RADIUS
                && Math.abs(cell.getY() - origin.getY()) <= VERTICAL_SEARCH_RADIUS;
    }

    private static boolean isOpenToWalkThrough(Level level, BlockPos cell) {
        if (!level.isInWorldBounds(cell) || !level.hasChunkAt(cell)) {
            return false;
        }
        VoxelShape collision = level.getBlockState(cell).getCollisionShape(level, cell);
        return collision.isEmpty() || collision.max(Direction.Axis.Y) < 1.0D;
    }

    @Nullable
    private static StandingSpot standingSpotIn(Level level, CompanionEntity companion, BlockPos cell) {
        if (!level.isInWorldBounds(cell) || !level.hasChunkAt(cell)) {
            return null;
        }
        Vec3 position = DismountHelper.findSafeDismountLocation(companion.getType(), level, cell, true);
        if (position == null) {
            return null;
        }
        AABB bounds = companion.getDimensions(Pose.STANDING).makeBoundingBox(position);
        BlockPos upperCorner = BlockPos.containing(bounds.maxX - 1.0E-7D, bounds.maxY - 1.0E-7D, bounds.maxZ - 1.0E-7D);
        if (!level.isInWorldBounds(upperCorner)
                || !level.hasChunkAt(upperCorner)
                || !level.noCollision(companion, bounds)
                || level.containsAnyLiquid(bounds)
                || DangerZones.reachesStandingSpot(level, position)) {
            return null;
        }
        return new StandingSpot(BlockPos.containing(position), position);
    }
}
