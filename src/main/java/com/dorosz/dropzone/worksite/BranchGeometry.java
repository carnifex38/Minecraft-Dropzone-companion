package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class BranchGeometry {
    private BranchGeometry() {}

    public static final int SHAFT_SIZE = 3;
    public static final int SHAFT_HALF_SPAN = SHAFT_SIZE / 2;
    public static final int STAIRCASE_SIZE = 3;
    public static final int BRANCH_GAP = 2;
    public static final int FLOOR_GAP = 2;

    public static BlockPos floorOrigin(WorkSiteMarkerBlockEntity site, int floorIndex) {
        return TunnelGeometry.origin(site).above(-floorIndex * (site.height() + FLOOR_GAP));
    }

    public static int requiredShaftDepth(WorkSiteMarkerBlockEntity site) {
        int lastBranchIndex = site.branchesPerFloor() - 1;
        return STAIRCASE_SIZE + lastBranchIndex * (site.width() + BRANCH_GAP) + site.width();
    }

    public static TunnelGeometry.Bounds shaftBounds(WorkSiteMarkerBlockEntity site, int floorIndex) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos floorOrigin = floorOrigin(site, floorIndex);

        int forwardExtent = requiredShaftDepth(site) - 1;

        BlockPos corner1 = floorOrigin.relative(side, -SHAFT_HALF_SPAN).above(site.height() - 1);
        BlockPos corner2 = floorOrigin.relative(forward, forwardExtent).relative(side, SHAFT_HALF_SPAN);

        return TunnelGeometry.Bounds.of(corner1, corner2);
    }

    public static TunnelGeometry.Bounds branchBounds(WorkSiteMarkerBlockEntity site, int floorIndex, int branchIndex, boolean positiveSide) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos floorOrigin = floorOrigin(site, floorIndex);

        int sign = positiveSide ? 1 : -1;
        int startOffset = SHAFT_HALF_SPAN + 1;
        int forwardStart = STAIRCASE_SIZE + branchIndex * (site.width() + BRANCH_GAP);

        BlockPos near = floorOrigin.relative(side, sign * startOffset).relative(forward, forwardStart);
        BlockPos far = floorOrigin.relative(side, sign * (startOffset + site.length() - 1))
                .relative(forward, forwardStart + site.width() - 1)
                .above(site.height() - 1);

        return TunnelGeometry.Bounds.of(near, far);
    }

    public static boolean contains(WorkSiteMarkerBlockEntity site, BlockPos pos) {
        for (int floor = 0; floor < site.floorCount(); floor++) {
            if (containsForFloor(site, floor, pos)) {
                return true;
            }
        }
        return false;
    }

    public static boolean containsForFloor(WorkSiteMarkerBlockEntity site, int floorIndex, BlockPos pos) {
        if (isWithin(shaftBounds(site, floorIndex), pos)) {
            return true;
        }
        for (int branch = 0; branch < site.branchesPerFloor(); branch++) {
            if (isWithin(branchBounds(site, floorIndex, branch, true), pos) || isWithin(branchBounds(site, floorIndex, branch, false), pos)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWithin(TunnelGeometry.Bounds bounds, BlockPos pos) {
        return bounds.contains(pos);
    }

    public static BlockPos approachWaypoint(WorkSiteMarkerBlockEntity site, Level level, BlockPos companionPos, BlockPos target) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);

        for (int floor = 0; floor < site.floorCount(); floor++) {
            BlockPos floorOrigin = floorOrigin(site, floor);
            if (isWithin(shaftBounds(site, floor), target)) {
                int dx = target.getX() - floorOrigin.getX();
                int dy = target.getY() - floorOrigin.getY();
                int dz = target.getZ() - floorOrigin.getZ();
                int f = dx * forward.getStepX() + dy * forward.getStepY() + dz * forward.getStepZ();
                int s = dx * side.getStepX() + dy * side.getStepY() + dz * side.getStepZ();
                if (f == 0) {
                    BlockPos nearbyOpen = nearestOpenCellInShaftEntranceRow(level, floorOrigin, side, site.height(), companionPos);
                    if (nearbyOpen != null) {
                        return nearbyOpen;
                    }
                    if (floor > 0) {
                        return shaftEntranceFallbackWaypoint(site, level, floor, target);
                    }
                }
                return floorOrigin.relative(forward, Math.max(f - 1, 0)).relative(side, s);
            }
            for (int branch = 0; branch < site.branchesPerFloor(); branch++) {
                if (isWithin(branchBounds(site, floor, branch, true), target)) {
                    return branchApproachWaypoint(floorOrigin, target, forward, side, true);
                }
                if (isWithin(branchBounds(site, floor, branch, false), target)) {
                    return branchApproachWaypoint(floorOrigin, target, forward, side, false);
                }
            }
        }
        return target;
    }

    @Nullable
    private static BlockPos nearestOpenCellInShaftEntranceRow(Level level, BlockPos floorOrigin, Direction side, int height, BlockPos companionPos) {
        BlockPos nearest = null;
        double nearestDistSqr = Double.MAX_VALUE;
        for (int s = -SHAFT_HALF_SPAN; s <= SHAFT_HALF_SPAN; s++) {
            for (int h = 0; h < height; h++) {
                BlockPos candidate = floorOrigin.relative(side, s).above(h);
                if (!level.getBlockState(candidate).isAir()) {
                    continue;
                }
                double distSqr = candidate.distSqr(companionPos);
                if (nearest == null || distSqr < nearestDistSqr) {
                    nearest = candidate;
                    nearestDistSqr = distSqr;
                }
            }
        }
        return nearest;
    }

    private static BlockPos shaftEntranceFallbackWaypoint(WorkSiteMarkerBlockEntity site, Level level, int floorIndex, BlockPos target) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos floorOrigin = floorOrigin(site, floorIndex);
        BlockPos xzRef = floorOrigin.relative(side, SHAFT_HALF_SPAN + 1);

        TunnelGeometry.Bounds previousSegment = staircaseSegmentBounds(site, floorIndex - 1);
        int topY = staircaseColumn(site).max().getY();
        StaircaseSlot[] rotation = staircaseRotation();

        BlockPos landing = nearestLandingCell(level, xzRef, forward, side, floorOrigin.getY(), target);
        if (landing != null) {
            return landing;
        }

        BlockPos best = null;
        double bestDistSqr = Double.MAX_VALUE;
        for (int treadRow = previousSegment.min().getY(); treadRow <= previousSegment.max().getY(); treadRow++) {
            StaircaseSlot active = rotation[Math.floorMod(topY - treadRow, rotation.length)];
            BlockPos xz = xzRef.relative(forward, active.localForward()).relative(side, active.localSide());
            BlockPos candidate = new BlockPos(xz.getX(), treadRow + 1, xz.getZ());
            if (!level.getBlockState(candidate).isAir()) {
                continue;
            }
            double distSqr = candidate.distSqr(target);
            if (best == null || distSqr < bestDistSqr) {
                best = candidate;
                bestDistSqr = distSqr;
            }
        }
        if (best != null) {
            return best;
        }
        return floorOrigin.relative(side, SHAFT_HALF_SPAN);
    }

    @Nullable
    private static BlockPos nearestLandingCell(Level level, BlockPos xzRef, Direction forward, Direction side, int landingY, BlockPos target) {
        BlockPos best = null;
        double bestDistSqr = Double.MAX_VALUE;
        for (StaircaseSlot slot : staircaseRotation()) {
            BlockPos xz = xzRef.relative(forward, slot.localForward()).relative(side, slot.localSide());
            BlockPos candidate = new BlockPos(xz.getX(), landingY, xz.getZ());
            if (!level.getBlockState(candidate).isAir() || !level.getBlockState(candidate.above()).isAir() || level.getBlockState(candidate.below()).isAir()) {
                continue;
            }
            double distSqr = candidate.distSqr(target);
            if (best == null || distSqr < bestDistSqr) {
                best = candidate;
                bestDistSqr = distSqr;
            }
        }
        return best;
    }

    private static BlockPos branchApproachWaypoint(BlockPos floorOrigin, BlockPos target, Direction forward, Direction side, boolean positiveSide) {
        int sign = positiveSide ? 1 : -1;

        int dx = target.getX() - floorOrigin.getX();
        int dy = target.getY() - floorOrigin.getY();
        int dz = target.getZ() - floorOrigin.getZ();
        int rawSide = dx * side.getStepX() + dy * side.getStepY() + dz * side.getStepZ();
        int rawForward = dx * forward.getStepX() + dy * forward.getStepY() + dz * forward.getStepZ();

        return floorOrigin.relative(side, rawSide - sign).relative(forward, rawForward);
    }

    public static TunnelGeometry.ScanResult findNextUnclearedPosition(
            WorkSiteMarkerBlockEntity site, Level level, BlockPos companionPos,
            Predicate<BlockPos> isPermanentlyFailed, Predicate<BlockPos> isRecentlyFailed
    ) {
        boolean sawRecentFailure = false;

        for (int floor = 0; floor < site.floorCount(); floor++) {
            TunnelGeometry.ScanResult floorScan = findNextUnclearedPositionForFloor(
                    site, floor, level, companionPos, isPermanentlyFailed, isRecentlyFailed
            );
            if (floorScan.outcome() == TunnelGeometry.ScanOutcome.FOUND
                    || floorScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK) {
                return floorScan;
            }
            sawRecentFailure |= floorScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
        }

        return new TunnelGeometry.ScanResult(
                sawRecentFailure ? TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE : TunnelGeometry.ScanOutcome.COMPLETE, null
        );
    }

    public static TunnelGeometry.ScanResult findNextUnclearedPositionForFloor(
            WorkSiteMarkerBlockEntity site, int floorIndex, Level level, BlockPos companionPos,
            Predicate<BlockPos> isPermanentlyFailed, Predicate<BlockPos> isRecentlyFailed
    ) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        boolean sawRecentFailure = false;

        TunnelGeometry.ScanResult shaftScan = scanBoxNearestFirst(
                shaftBounds(site, floorIndex), forward, level, companionPos, isPermanentlyFailed, isRecentlyFailed
        );
        if (shaftScan.outcome() == TunnelGeometry.ScanOutcome.FOUND
                || shaftScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK) {
            return shaftScan;
        }
        sawRecentFailure |= shaftScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;

        for (int branch = 0; branch < site.branchesPerFloor(); branch++) {
            TunnelGeometry.ScanResult positiveScan = scanBoxNearestFirst(
                    branchBounds(site, floorIndex, branch, true), side, level, companionPos, isPermanentlyFailed, isRecentlyFailed
            );
            if (positiveScan.outcome() == TunnelGeometry.ScanOutcome.FOUND
                    || positiveScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK) {
                return positiveScan;
            }
            sawRecentFailure |= positiveScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;

            TunnelGeometry.ScanResult negativeScan = scanBoxNearestFirst(
                    branchBounds(site, floorIndex, branch, false), side.getOpposite(), level, companionPos, isPermanentlyFailed, isRecentlyFailed
            );
            if (negativeScan.outcome() == TunnelGeometry.ScanOutcome.FOUND
                    || negativeScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK) {
                return negativeScan;
            }
            sawRecentFailure |= negativeScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
        }

        return new TunnelGeometry.ScanResult(
                sawRecentFailure ? TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE : TunnelGeometry.ScanOutcome.COMPLETE, null
        );
    }

    private enum PositionCheck {
        UNLOADED,
        SKIP,
        PERMANENTLY_FAILED,
        RECENTLY_FAILED,
        CANDIDATE
    }

    private static PositionCheck checkPosition(Level level, BlockPos pos, Predicate<BlockPos> isPermanentlyFailed, Predicate<BlockPos> isRecentlyFailed) {
        if (!level.isAreaLoaded(pos, 0)) {
            return PositionCheck.UNLOADED;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return PositionCheck.SKIP;
        }
        if (state.getDestroySpeed(level, pos) < 0) {
            return PositionCheck.SKIP;
        }
        if (isPermanentlyFailed.test(pos)) {
            return PositionCheck.PERMANENTLY_FAILED;
        }
        if (isRecentlyFailed.test(pos)) {
            return PositionCheck.RECENTLY_FAILED;
        }
        return PositionCheck.CANDIDATE;
    }

    private static TunnelGeometry.ScanResult scanBoxNearestFirst(
            TunnelGeometry.Bounds bounds, Direction sweepDirection, Level level, BlockPos companionPos,
            Predicate<BlockPos> isPermanentlyFailed, Predicate<BlockPos> isRecentlyFailed
    ) {
        int minX = bounds.min().getX();
        int maxX = bounds.max().getX();
        int minY = bounds.min().getY();
        int maxY = bounds.max().getY();
        int minZ = bounds.min().getZ();
        int maxZ = bounds.max().getZ();
        boolean sawRecentFailure = false;
        boolean sawPermanentFailure = false;

        switch (sweepDirection.getAxis()) {
            case X -> {
                int step = sweepDirection.getStepX();
                for (int x = step > 0 ? minX : maxX; step > 0 ? x <= maxX : x >= minX; x += step) {
                    for (int y = minY; y <= maxY; y++) {
                        BlockPos nearest = null;
                        double nearestDistSqr = Double.MAX_VALUE;
                        for (int z = minZ; z <= maxZ; z++) {
                            BlockPos pos = new BlockPos(x, y, z);
                            PositionCheck check = checkPosition(level, pos, isPermanentlyFailed, isRecentlyFailed);
                            if (check == PositionCheck.UNLOADED) {
                                return new TunnelGeometry.ScanResult(TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK, null);
                            }
                            if (check == PositionCheck.SKIP) {
                                continue;
                            }
                            if (check == PositionCheck.PERMANENTLY_FAILED) {
                                sawPermanentFailure = true;
                                continue;
                            }
                            if (check == PositionCheck.RECENTLY_FAILED) {
                                sawRecentFailure = true;
                                continue;
                            }
                            double distSqr = pos.distSqr(companionPos);
                            if (nearest == null || distSqr < nearestDistSqr) {
                                nearest = pos;
                                nearestDistSqr = distSqr;
                            }
                        }
                        if (nearest != null) {
                            return new TunnelGeometry.ScanResult(TunnelGeometry.ScanOutcome.FOUND, nearest);
                        }
                    }
                }
            }
            case Y -> {
                int step = sweepDirection.getStepY();
                for (int y = step > 0 ? minY : maxY; step > 0 ? y <= maxY : y >= minY; y += step) {
                    BlockPos nearest = null;
                    double nearestDistSqr = Double.MAX_VALUE;
                    for (int x = minX; x <= maxX; x++) {
                        for (int z = minZ; z <= maxZ; z++) {
                            BlockPos pos = new BlockPos(x, y, z);
                            PositionCheck check = checkPosition(level, pos, isPermanentlyFailed, isRecentlyFailed);
                            if (check == PositionCheck.UNLOADED) {
                                return new TunnelGeometry.ScanResult(TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK, null);
                            }
                            if (check == PositionCheck.SKIP) {
                                continue;
                            }
                            if (check == PositionCheck.PERMANENTLY_FAILED) {
                                sawPermanentFailure = true;
                                continue;
                            }
                            if (check == PositionCheck.RECENTLY_FAILED) {
                                sawRecentFailure = true;
                                continue;
                            }
                            double distSqr = pos.distSqr(companionPos);
                            if (nearest == null || distSqr < nearestDistSqr) {
                                nearest = pos;
                                nearestDistSqr = distSqr;
                            }
                        }
                    }
                    if (nearest != null) {
                        return new TunnelGeometry.ScanResult(TunnelGeometry.ScanOutcome.FOUND, nearest);
                    }
                }
            }
            case Z -> {
                int step = sweepDirection.getStepZ();
                for (int z = step > 0 ? minZ : maxZ; step > 0 ? z <= maxZ : z >= minZ; z += step) {
                    for (int y = minY; y <= maxY; y++) {
                        BlockPos nearest = null;
                        double nearestDistSqr = Double.MAX_VALUE;
                        for (int x = minX; x <= maxX; x++) {
                            BlockPos pos = new BlockPos(x, y, z);
                            PositionCheck check = checkPosition(level, pos, isPermanentlyFailed, isRecentlyFailed);
                            if (check == PositionCheck.UNLOADED) {
                                return new TunnelGeometry.ScanResult(TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK, null);
                            }
                            if (check == PositionCheck.SKIP) {
                                continue;
                            }
                            if (check == PositionCheck.PERMANENTLY_FAILED) {
                                sawPermanentFailure = true;
                                continue;
                            }
                            if (check == PositionCheck.RECENTLY_FAILED) {
                                sawRecentFailure = true;
                                continue;
                            }
                            double distSqr = pos.distSqr(companionPos);
                            if (nearest == null || distSqr < nearestDistSqr) {
                                nearest = pos;
                                nearestDistSqr = distSqr;
                            }
                        }
                        if (nearest != null) {
                            return new TunnelGeometry.ScanResult(TunnelGeometry.ScanOutcome.FOUND, nearest);
                        }
                    }
                }
            }
        }

        return new TunnelGeometry.ScanResult(
                sawRecentFailure || sawPermanentFailure ? TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE : TunnelGeometry.ScanOutcome.COMPLETE, null
        );
    }

    public static TunnelGeometry.Bounds staircaseColumn(WorkSiteMarkerBlockEntity site) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos topOrigin = TunnelGeometry.origin(site);
        BlockPos bottomOrigin = floorOrigin(site, site.floorCount() - 1);

        int sideOffset = SHAFT_HALF_SPAN + 1;

        BlockPos corner1 = topOrigin.relative(side, sideOffset).above(site.height() - 1);
        BlockPos corner2 = bottomOrigin.relative(forward, STAIRCASE_SIZE - 1).relative(side, sideOffset + STAIRCASE_SIZE - 1);

        return TunnelGeometry.Bounds.of(corner1, corner2);
    }

    public static boolean hasStaircaseFlightBelow(WorkSiteMarkerBlockEntity site, int floorIndex) {
        return floorIndex >= 0 && floorIndex < site.floorCount() - 1;
    }

    public static TunnelGeometry.Bounds staircaseSegmentBounds(WorkSiteMarkerBlockEntity site, int floorIndex) {
        if (!hasStaircaseFlightBelow(site, floorIndex)) {
            throw new IllegalArgumentException("floor " + floorIndex + " of " + site.floorCount() + " has no staircase flight below it");
        }
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos floorOrigin = floorOrigin(site, floorIndex);
        BlockPos nextFloorOrigin = floorOrigin(site, floorIndex + 1);
        int sideOffset = SHAFT_HALF_SPAN + 1;
        int topY = floorIndex == 0 ? floorOrigin.getY() + site.height() - 1 : floorOrigin.getY() - 1;

        BlockPos corner1 = floorOrigin.relative(side, sideOffset).atY(topY);
        BlockPos corner2 = nextFloorOrigin.relative(forward, STAIRCASE_SIZE - 1).relative(side, sideOffset + STAIRCASE_SIZE - 1);

        return TunnelGeometry.Bounds.of(corner1, corner2);
    }

    public static boolean isWithinStaircaseSegment(WorkSiteMarkerBlockEntity site, int floorIndex, BlockPos pos) {
        return hasStaircaseFlightBelow(site, floorIndex) && isWithin(staircaseSegmentBounds(site, floorIndex), pos);
    }

    private record StaircaseSlot(int localForward, int localSide) {}

    private static StaircaseSlot[] staircaseRotation() {
        return new StaircaseSlot[] {
                new StaircaseSlot(1, 0),
                new StaircaseSlot(2, 0),
                new StaircaseSlot(2, 1),
                new StaircaseSlot(2, 2),
                new StaircaseSlot(1, 2),
                new StaircaseSlot(0, 2),
                new StaircaseSlot(0, 1),
                new StaircaseSlot(0, 0),
        };
    }

    private static BlockPos staircaseCellPos(WorkSiteMarkerBlockEntity site, Direction forward, Direction side, int localForward, int localSide, int y) {
        BlockPos xzRef = TunnelGeometry.origin(site).relative(side, SHAFT_HALF_SPAN + 1);
        BlockPos xz = xzRef.relative(forward, localForward).relative(side, localSide);
        return new BlockPos(xz.getX(), y, xz.getZ());
    }

    private static BlockState staircaseCellState(WorkSiteMarkerBlockEntity site, int localForward, int localSide, int y, Block material) {
        if (localForward == 1 && localSide == 1) {
            return material.defaultBlockState();
        }

        StaircaseSlot[] rotation = staircaseRotation();
        int topY = staircaseColumn(site).max().getY();
        StaircaseSlot active = rotation[Math.floorMod(topY - y, rotation.length)];

        if (localForward == active.localForward() && localSide == active.localSide()) {
            return material.defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    public static boolean staircaseCellAlreadyMatchesExpected(WorkSiteMarkerBlockEntity site, Level level, BlockPos pos, Block material) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos xzRef = TunnelGeometry.origin(site).relative(side, SHAFT_HALF_SPAN + 1);
        int dx = pos.getX() - xzRef.getX();
        int dz = pos.getZ() - xzRef.getZ();
        int localForward = dx * forward.getStepX() + dz * forward.getStepZ();
        int localSide = dx * side.getStepX() + dz * side.getStepZ();
        BlockState expected = staircaseCellState(site, localForward, localSide, pos.getY(), material);
        return level.getBlockState(pos).equals(expected);
    }

    public record StaircaseScanResult(TunnelGeometry.ScanOutcome outcome, @Nullable BlockPos pos, @Nullable BlockState expectedState) {}

    public static StaircaseScanResult findNextIncompleteStaircaseCell(
            WorkSiteMarkerBlockEntity site, Level level, BlockPos companionPos, Block material,
            Predicate<BlockPos> isPermanentlyFailed, Predicate<BlockPos> isRecentlyFailed
    ) {
        TunnelGeometry.Bounds column = staircaseColumn(site);
        return findNextIncompleteStaircaseCellInRange(
                site, column.max().getY(), column.min().getY(), level, companionPos, material, isPermanentlyFailed, isRecentlyFailed
        );
    }

    public static StaircaseScanResult findNextIncompleteStaircaseCellForFloor(
            WorkSiteMarkerBlockEntity site, int floorIndex, Level level, BlockPos companionPos, Block material,
            Predicate<BlockPos> isPermanentlyFailed, Predicate<BlockPos> isRecentlyFailed
    ) {
        if (!hasStaircaseFlightBelow(site, floorIndex)) {
            return new StaircaseScanResult(TunnelGeometry.ScanOutcome.COMPLETE, null, null);
        }
        TunnelGeometry.Bounds segment = staircaseSegmentBounds(site, floorIndex);
        return findNextIncompleteStaircaseCellInRange(
                site, segment.max().getY(), segment.min().getY(), level, companionPos, material, isPermanentlyFailed, isRecentlyFailed
        );
    }

    private static StaircaseScanResult findNextIncompleteStaircaseCellInRange(
            WorkSiteMarkerBlockEntity site, int topY, int bottomY, Level level, BlockPos companionPos, Block material,
            Predicate<BlockPos> isPermanentlyFailed, Predicate<BlockPos> isRecentlyFailed
    ) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        boolean sawRecentFailure = false;
        boolean sawPermanentFailure = false;

        for (int y = topY; y >= bottomY; y--) {
            BlockPos nearest = null;
            BlockState nearestExpected = null;
            double nearestDistSqr = Double.MAX_VALUE;
            BlockPos cellToFillWhereTheCompanionStands = null;
            BlockState expectedWhereTheCompanionStands = null;
            for (int localForward = 0; localForward < STAIRCASE_SIZE; localForward++) {
                for (int localSide = 0; localSide < STAIRCASE_SIZE; localSide++) {
                    BlockPos pos = staircaseCellPos(site, forward, side, localForward, localSide, y);
                    if (!level.isAreaLoaded(pos, 0)) {
                        return new StaircaseScanResult(TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK, null, null);
                    }
                    BlockState current = level.getBlockState(pos);
                    BlockState expected = staircaseCellState(site, localForward, localSide, y, material);
                    if (current.equals(expected)) {
                        continue;
                    }
                    if (!current.isAir() && current.getDestroySpeed(level, pos) < 0) {
                        sawPermanentFailure = true;
                        continue;
                    }
                    if (isPermanentlyFailed.test(pos)) {
                        sawPermanentFailure = true;
                        continue;
                    }
                    if (isRecentlyFailed.test(pos)) {
                        sawRecentFailure = true;
                        continue;
                    }
                    if (current.isAir() && pos.getX() == companionPos.getX() && pos.getZ() == companionPos.getZ() && Math.abs(pos.getY() - companionPos.getY()) <= 1) {
                        cellToFillWhereTheCompanionStands = pos;
                        expectedWhereTheCompanionStands = expected;
                        continue;
                    }
                    double distSqr = pos.distSqr(companionPos);
                    if (nearest == null || distSqr < nearestDistSqr) {
                        nearest = pos;
                        nearestExpected = expected;
                        nearestDistSqr = distSqr;
                    }
                }
            }
            if (nearest != null) {
                return new StaircaseScanResult(TunnelGeometry.ScanOutcome.FOUND, nearest, nearestExpected);
            }
            if (cellToFillWhereTheCompanionStands != null) {
                return new StaircaseScanResult(TunnelGeometry.ScanOutcome.FOUND, cellToFillWhereTheCompanionStands, expectedWhereTheCompanionStands);
            }
        }

        return new StaircaseScanResult(
                sawRecentFailure || sawPermanentFailure ? TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE : TunnelGeometry.ScanOutcome.COMPLETE,
                null, null
        );
    }

    public static BlockPos staircaseApproachWaypoint(WorkSiteMarkerBlockEntity site, Level level, BlockPos target) {
        BlockPos above = target.above(1);
        if (level.getBlockState(above).isAir()) {
            return above;
        }
        BlockPos besideAbove = nearestOpenStaircaseCellInRow(site, level, above);
        if (besideAbove != null) {
            return besideAbove;
        }
        return staircaseShaftFallbackWaypoint(site, target);
    }

    @Nullable
    private static BlockPos nearestOpenStaircaseCellInRow(WorkSiteMarkerBlockEntity site, Level level, BlockPos near) {
        TunnelGeometry.Bounds column = staircaseColumn(site);
        if (near.getY() > column.max().getY()) {
            return null;
        }
        BlockPos best = null;
        double bestDistSqr = Double.MAX_VALUE;
        for (int x = column.min().getX(); x <= column.max().getX(); x++) {
            for (int z = column.min().getZ(); z <= column.max().getZ(); z++) {
                BlockPos candidate = new BlockPos(x, near.getY(), z);
                if (!level.getBlockState(candidate).isAir() || !level.getBlockState(candidate.above()).isAir()) {
                    continue;
                }
                double distSqr = candidate.distSqr(near);
                if (best == null || distSqr < bestDistSqr) {
                    best = candidate;
                    bestDistSqr = distSqr;
                }
            }
        }
        return best;
    }

    private static BlockPos staircaseShaftFallbackWaypoint(WorkSiteMarkerBlockEntity site, BlockPos target) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        int topY = staircaseColumn(site).max().getY();
        int blocksBelowTheTopFloor = topY - (site.height() - 1) - target.getY();
        int floorIndex = blocksBelowTheTopFloor <= 0 ? 0 : (blocksBelowTheTopFloor - 1) / (site.height() + FLOOR_GAP);
        BlockPos floorOrigin = floorOrigin(site, floorIndex);

        int dx = target.getX() - floorOrigin.getX();
        int dy = target.getY() - floorOrigin.getY();
        int dz = target.getZ() - floorOrigin.getZ();
        int f = dx * forward.getStepX() + dy * forward.getStepY() + dz * forward.getStepZ();

        int forwardExtent = requiredShaftDepth(site) - 1;
        int clampedForward = Math.max(0, Math.min(f, forwardExtent));

        BlockPos xz = floorOrigin.relative(forward, clampedForward).relative(side, SHAFT_HALF_SPAN);
        return new BlockPos(xz.getX(), floorOrigin.getY(), xz.getZ());
    }

    public enum PieceType {
        SHAFT,
        BRANCH,
        STAIRCASE
    }

    public record Piece(TunnelGeometry.Bounds bounds, PieceType type) {}

    public static TunnelGeometry.Bounds enclosingBounds(WorkSiteMarkerBlockEntity site) {
        TunnelGeometry.Bounds enclosing = shaftBounds(site, 0);
        for (Piece piece : compute(site)) {
            enclosing = enclosing.enclosing(piece.bounds());
        }
        return enclosing;
    }

    public static List<Piece> compute(WorkSiteMarkerBlockEntity site) {
        List<Piece> pieces = new ArrayList<>();
        for (int floor = 0; floor < site.floorCount(); floor++) {
            pieces.add(new Piece(shaftBounds(site, floor), PieceType.SHAFT));
            for (int branch = 0; branch < site.branchesPerFloor(); branch++) {
                pieces.add(new Piece(branchBounds(site, floor, branch, true), PieceType.BRANCH));
                pieces.add(new Piece(branchBounds(site, floor, branch, false), PieceType.BRANCH));
            }
        }
        if (site.floorCount() > 1) {
            pieces.add(new Piece(staircaseColumn(site), PieceType.STAIRCASE));
        }
        return pieces;
    }
}
