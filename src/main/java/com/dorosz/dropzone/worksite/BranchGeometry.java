package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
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

        return minMax(corner1, corner2);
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

        return minMax(near, far);
    }

    private static TunnelGeometry.Bounds connectorBounds(WorkSiteMarkerBlockEntity site, int floorIndex) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos floorOrigin = floorOrigin(site, floorIndex);

        int forwardExtent = requiredShaftDepth(site) - 1;

        BlockPos corner1 = floorOrigin.relative(side, -SHAFT_HALF_SPAN).below(1);
        BlockPos corner2 = floorOrigin.relative(forward, forwardExtent).relative(side, SHAFT_HALF_SPAN).below(FLOOR_GAP);

        return minMax(corner1, corner2);
    }

    public static boolean contains(WorkSiteMarkerBlockEntity site, BlockPos pos) {
        for (int floor = 0; floor < site.floorCount(); floor++) {
            if (isWithin(shaftBounds(site, floor), pos)) {
                return true;
            }
            for (int branch = 0; branch < site.branchesPerFloor(); branch++) {
                if (isWithin(branchBounds(site, floor, branch, true), pos) || isWithin(branchBounds(site, floor, branch, false), pos)) {
                    return true;
                }
            }
            if (floor < site.floorCount() - 1 && isWithin(connectorBounds(site, floor), pos)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWithin(TunnelGeometry.Bounds bounds, BlockPos pos) {
        return pos.getX() >= bounds.min().getX() && pos.getX() <= bounds.max().getX()
                && pos.getY() >= bounds.min().getY() && pos.getY() <= bounds.max().getY()
                && pos.getZ() >= bounds.min().getZ() && pos.getZ() <= bounds.max().getZ();
    }

    public static BlockPos approachWaypoint(WorkSiteMarkerBlockEntity site, BlockPos target) {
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
            if (floor < site.floorCount() - 1 && isWithin(connectorBounds(site, floor), target)) {
                return target.above(1);
            }
        }
        return target;
    }

    private static BlockPos branchApproachWaypoint(BlockPos floorOrigin, BlockPos target, Direction forward, Direction side, boolean positiveSide) {
        int sign = positiveSide ? 1 : -1;

        int dx = target.getX() - floorOrigin.getX();
        int dy = target.getY() - floorOrigin.getY();
        int dz = target.getZ() - floorOrigin.getZ();
        int rawSide = dx * side.getStepX() + dy * side.getStepY() + dz * side.getStepZ();
        int rawForward = dx * forward.getStepX() + dy * forward.getStepY() + dz * forward.getStepZ();

        // Step one unit back toward the shaft, unconditionally - unlike a tunnel/shaft's own f=0
        // case (which clamps at its own entrance, a point already proven walkable by the one-time
        // claim probe), a branch's first row has no such natural floor to clamp at: the position one
        // step further inward always lands inside the shaft chamber itself, which scan order
        // guarantees is already fully cleared (shaft-before-branches) by the time any branch target
        // is ever offered. Clamping here at the branch's own first row instead - as an earlier
        // version of this method did - made the waypoint equal the (still solid) target itself for
        // every branch's first row, which the companion could never path to.
        return floorOrigin.relative(side, rawSide - sign).relative(forward, rawForward);
    }

    public static TunnelGeometry.ScanResult findNextUnclearedPosition(
            WorkSiteMarkerBlockEntity site, Level level, BlockPos companionPos,
            Predicate<BlockPos> isPermanentlyFailed, Predicate<BlockPos> isRecentlyFailed
    ) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        boolean sawRecentFailure = false;

        for (int floor = 0; floor < site.floorCount(); floor++) {
            TunnelGeometry.ScanResult shaftScan = scanBoxNearestFirst(
                    shaftBounds(site, floor), forward, level, companionPos, isPermanentlyFailed, isRecentlyFailed
            );
            if (shaftScan.outcome() == TunnelGeometry.ScanOutcome.FOUND
                    || shaftScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK) {
                return shaftScan;
            }
            sawRecentFailure |= shaftScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;

            for (int branch = 0; branch < site.branchesPerFloor(); branch++) {
                TunnelGeometry.ScanResult positiveScan = scanBoxNearestFirst(
                        branchBounds(site, floor, branch, true), side, level, companionPos, isPermanentlyFailed, isRecentlyFailed
                );
                if (positiveScan.outcome() == TunnelGeometry.ScanOutcome.FOUND
                        || positiveScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK) {
                    return positiveScan;
                }
                sawRecentFailure |= positiveScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;

                TunnelGeometry.ScanResult negativeScan = scanBoxNearestFirst(
                        branchBounds(site, floor, branch, false), side.getOpposite(), level, companionPos, isPermanentlyFailed, isRecentlyFailed
                );
                if (negativeScan.outcome() == TunnelGeometry.ScanOutcome.FOUND
                        || negativeScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK) {
                    return negativeScan;
                }
                sawRecentFailure |= negativeScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
            }

            if (floor < site.floorCount() - 1) {
                TunnelGeometry.ScanResult connectorScan = scanBoxNearestFirst(
                        connectorBounds(site, floor), Direction.DOWN, level, companionPos, isPermanentlyFailed, isRecentlyFailed
                );
                if (connectorScan.outcome() == TunnelGeometry.ScanOutcome.FOUND
                        || connectorScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK) {
                    return connectorScan;
                }
                sawRecentFailure |= connectorScan.outcome() == TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE;
            }
        }

        return new TunnelGeometry.ScanResult(
                sawRecentFailure ? TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE : TunnelGeometry.ScanOutcome.COMPLETE, null
        );
    }

    private enum PositionCheck {
        UNLOADED,
        SKIP,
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
            return PositionCheck.SKIP;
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

        switch (sweepDirection.getAxis()) {
            case X -> {
                int step = sweepDirection.getStepX();
                for (int x = step > 0 ? minX : maxX; step > 0 ? x <= maxX : x >= minX; x += step) {
                    // Height (y) is part of this slice's own cross-section, not the sweep axis - a
                    // higher row's own waypoint math assumes this same slice's floor row is already
                    // clear (see BranchGeometry.branchApproachWaypoint), so the floor row must always
                    // be exhausted before any row above it is ever offered as a target.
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
                    // Same floor-before-ceiling reasoning as the X case above - y is this slice's
                    // own cross-section here too, not the sweep axis.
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
                sawRecentFailure ? TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE : TunnelGeometry.ScanOutcome.COMPLETE, null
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

        return minMax(corner1, corner2);
    }

    public enum PieceType {
        SHAFT,
        BRANCH,
        STAIRCASE
    }

    public record Piece(TunnelGeometry.Bounds bounds, PieceType type) {}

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

    private static TunnelGeometry.Bounds minMax(BlockPos corner1, BlockPos corner2) {
        int minX = Math.min(corner1.getX(), corner2.getX());
        int minY = Math.min(corner1.getY(), corner2.getY());
        int minZ = Math.min(corner1.getZ(), corner2.getZ());
        int maxX = Math.max(corner1.getX(), corner2.getX());
        int maxY = Math.max(corner1.getY(), corner2.getY());
        int maxZ = Math.max(corner1.getZ(), corner2.getZ());
        return new TunnelGeometry.Bounds(new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ));
    }
}
