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

    public static boolean contains(WorkSiteMarkerBlockEntity site, BlockPos pos) {
        for (int floor = 0; floor < site.floorCount(); floor++) {
            if (containsForFloor(site, floor, pos)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Same as {@link #contains}, but scoped to one floor's own shaft and branches - used by
     * {@link com.dorosz.dropzone.ai.mining.CompanionMiningController}'s stuck-recovery digging, which
     * must never touch a floor other than the one currently active. A live report caught exactly this:
     * by the time a floor's own staircase segment is building, that floor's own shaft/branches are
     * already fully dug (all air), so the whole-site {@link #contains} check's only remaining solid
     * matches belong to some *other* floor - almost always the next one down, since it sits directly
     * beneath. Stuck on the staircase's last couple of cells, recovery would reach straight past them
     * into the next floor's own shaft instead, silently violating the same dig-then-stairs-then-next-
     * floor order the rest of this class exists to enforce.
     */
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
        return pos.getX() >= bounds.min().getX() && pos.getX() <= bounds.max().getX()
                && pos.getY() >= bounds.min().getY() && pos.getY() <= bounds.max().getY()
                && pos.getZ() >= bounds.min().getZ() && pos.getZ() <= bounds.max().getZ();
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
                // f=0 has no earlier slice of its own to retreat into - and unlike every deeper
                // slice (a single cell wide once s is fixed), the shaft's own entrance is a whole
                // width-by-height cross-section, most of which still needs its own separate visit.
                // Once any one of those cells is dug, it's a far closer, already-proven-reachable
                // stepping stone than either fallback below for every other cell still waiting in
                // the same row - a live report found the companion successfully digging one f=0
                // cell, then freezing on the very next one, because the fallback below is a single
                // fixed point that has no idea the companion (and an open path to it) is now
                // sitting right next to the new target instead of back at the original entrance.
                if (f == 0) {
                    BlockPos nearbyOpen = nearestOpenCellInShaftEntranceRow(level, floorOrigin, side, site.height(), companionPos);
                    if (nearbyOpen != null) {
                        return nearbyOpen;
                    }
                    // Nothing in this row has been dug yet - this is genuinely the first visit.
                    // Floor 0's own entrance was already verified reachable once, at claim time;
                    // every deeper floor's own entrance never was, and a separate live report found
                    // this same clamp landing exactly on the (still solid, undug) target itself
                    // there - a genuinely unreachable waypoint, not merely a suboptimal one.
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

    /**
     * The shaft's own entrance (forward offset 0) spans its full width-by-height cross-section, not
     * a single cell - searches every other cell in it for one that's already open (dug on an earlier
     * visit to this same row), nearest to the *companion's own current position* rather than the
     * target. Nearest-to-target was tried first and still froze: the dig scan's own "nearest
     * uncleared cell" order digs cells in this row in whatever order is closest at the time, not
     * necessarily contiguously, so an open cell nearest the target can still be a disconnected
     * island the companion has no real path to - whereas the companion's own position is by
     * definition standing in open, reachable space, so the open cell nearest to *it* is the one
     * most likely still connected to wherever it's actually standing (typically right where it just
     * finished digging). Returns {@code null} only when the whole row is still solid - genuinely the
     * first visit here.
     */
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

    /**
     * The only region guaranteed already built by the time a floor beyond the first starts its own
     * digging is the staircase segment immediately *above* it - the previous floor's own segment,
     * which the companion physically descended through to arrive here (per the interleaved
     * dig-then-build design, this floor's own segment doesn't exist yet). Simply being open air
     * somewhere in it isn't enough to stand on, though: only one of a level's 9 cells (that level's
     * own active tread) ever has solid ground directly beneath it, and which column that is cycles
     * through all 8 of the ring's positions as the rotation descends - so a live report found the
     * *bottom* row's own tread landing in the ring's farthest corner from the shaft, up to ~2.8 blocks
     * of pure sideways detour on top of the vertical distance already involved, pushing the total
     * comfortably past {@code MINE_RANGE} for a taller configuration. This searches every row of the
     * previous segment instead of assuming its bottom row is the best one - each row's own already-
     * built tread is an equally valid place to stand, and since the ring visits most or all of its 8
     * columns across one segment's own height, one of them is reliably much closer to both the shaft
     * and the current target than the bottom row's own tread happens to be. Verified against the real
     * world rather than assumed, in case the "rotation never repeats a column on two consecutive
     * levels" invariant is ever violated by a bug elsewhere.
     */
    private static BlockPos shaftEntranceFallbackWaypoint(WorkSiteMarkerBlockEntity site, Level level, int floorIndex, BlockPos target) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos floorOrigin = floorOrigin(site, floorIndex);
        BlockPos xzRef = floorOrigin.relative(side, SHAFT_HALF_SPAN + 1);

        TunnelGeometry.Bounds previousSegment = staircaseSegmentBounds(site, floorIndex - 1);
        int topY = staircaseColumn(site).max().getY();
        StaircaseSlot[] rotation = staircaseRotation();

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
        // Should never happen (the rotation guarantees at least the bottom row's own cell is open) -
        // falls back to the shaft's own edge at this row, at least not obviously worse than before.
        return floorOrigin.relative(side, SHAFT_HALF_SPAN);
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

    /**
     * Scans every floor's shaft chamber and branch tunnels in one call - used for whole-site
     * verification (GameTests confirm a finished site is genuinely fully dug end to end). The
     * companion's own per-tick dispatch uses {@link #findNextUnclearedPositionForFloor} instead,
     * one floor at a time: per an explicit design decision, a floor's shaft/branches are dug, then
     * that floor's own staircase segment is built immediately, before the next floor's shaft is
     * ever touched - the staircase's own 3x3 footprint is the only place a floor is ever breached,
     * so there is no separate connector to scan between floors at all.
     */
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

    /**
     * One floor's own slice of the staircase column - its own chamber height, plus (unless it's
     * the last floor) the {@code FLOOR_GAP} rows immediately beneath it that lead into the next
     * floor's own ceiling. {@link com.dorosz.dropzone.ai.mining.CompanionMiningController} builds
     * these one at a time, floor by floor, instead of the whole column at once: per an explicit
     * user decision, the staircase's own 3x3 footprint is now the *only* place a floor is ever dug
     * through, so the companion has nowhere else to descend from until this floor's own segment is
     * finished.
     */
    public static TunnelGeometry.Bounds staircaseSegmentBounds(WorkSiteMarkerBlockEntity site, int floorIndex) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos floorOrigin = floorOrigin(site, floorIndex);
        int sideOffset = SHAFT_HALF_SPAN + 1;
        int bottomOffset = floorIndex < site.floorCount() - 1 ? -FLOOR_GAP : 0;

        BlockPos corner1 = floorOrigin.relative(side, sideOffset).above(site.height() - 1);
        BlockPos corner2 = floorOrigin.relative(forward, STAIRCASE_SIZE - 1).relative(side, sideOffset + STAIRCASE_SIZE - 1).above(bottomOffset);

        return minMax(corner1, corner2);
    }

    /**
     * Whether {@code pos} lies within one floor's own slice of the staircase column - used by
     * {@link com.dorosz.dropzone.ai.mining.CompanionMiningController}'s stuck-recovery digging to
     * safely bridge from a previous, already-finished floor's segment into the current floor's own
     * shaft: while a floor is still in its dig phase, its own staircase segment is guaranteed
     * completely untouched native rock (building never starts before digging finishes), so there is
     * nothing there yet to protect - unlike an earlier, already-built floor's segment, which must
     * never be touched.
     */
    public static boolean isWithinStaircaseSegment(WorkSiteMarkerBlockEntity site, int floorIndex, BlockPos pos) {
        return isWithin(staircaseSegmentBounds(site, floorIndex), pos);
    }

    /**
     * All 8 non-pillar cells of a staircase level's 3x3 footprint - the 4 face-adjacent cells and
     * the 4 diagonal corners, every one of them, per an explicit user correction ("since this is a
     * 3x3 stair case each block has to step up around it") over an earlier version that only used
     * the 4 face-adjacent cells. Ordered as a single unbroken ring around the pillar, each entry
     * exactly one orthogonal step from the last - verified: {@code (1,0)->(2,0)->(2,1)->(2,2)->
     * (1,2)->(0,2)->(0,1)->(0,0)}, wrapping back to {@code (1,0)} - so walking the ring in order is
     * always a plain 1-block-and-1-up step, never a diagonal one.
     */
    private record StaircaseSlot(int localForward, int localSide) {}

    private static StaircaseSlot[] staircaseRotation() {
        return new StaircaseSlot[] {
                new StaircaseSlot(1, 0), // nearest the shaft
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

    /**
     * The pillar (center) is always a plain block of the chosen material. Of the ring's 8 cells
     * ({@link #staircaseRotation}), exactly one is solid at any given level, cycling through all 8
     * as {@code y} decreases - so a full turn around the pillar takes 8 levels - and the other 7
     * stay open air, exactly like the pillar's own 8 neighbors always have: this is a spiral
     * wrapping the *outside* of a solid column, not a sealed shaft with a single notch cut into it.
     * The active cell is always a plain block too, never a vanilla {@code stairs} blockstate - an
     * explicit user correction ("stop using step blocks and just use normal blocks") over an
     * earlier version that placed a real stairs shape there - so there is no facing or shape to
     * compute, only air-or-material.
     */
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

    /**
     * Finds the next staircase cell that doesn't yet match its intended final block state, across
     * the whole column (every floor) - used for whole-site verification (GameTests confirm a
     * finished site's staircase is genuinely fully built end to end). The companion's own per-tick
     * dispatch uses {@link #findNextIncompleteStaircaseCellForFloor} instead, one floor's own
     * segment at a time.
     */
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
        TunnelGeometry.Bounds segment = staircaseSegmentBounds(site, floorIndex);
        return findNextIncompleteStaircaseCellInRange(
                site, segment.max().getY(), segment.min().getY(), level, companionPos, material, isPermanentlyFailed, isRecentlyFailed
        );
    }

    /**
     * Scans top to bottom, one full level (all 9 cells of that {@code y}) at a time - strict order,
     * since the row below a level stays untouched, solid, virgin rock exactly until that level's
     * own turn, which is what makes {@link #staircaseApproachWaypoint} safe and is also why
     * {@link StaircaseMaterials} excludes falling blocks: a level below is never dug out before the
     * level above it is finished. Stateless and re-derived from scratch every call, matching every
     * other scan in this class - "already matches" is the only skip condition specific to this
     * scan (everything else mirrors {@link #findNextUnclearedPosition}'s unloaded/permanently-
     * failed/recently-failed handling exactly), and it only ever fires once this pass has itself
     * placed the deliberate material there - coincidentally-matching native terrain is never
     * treated as "good enough" on its own, since a mismatch always exists to begin with.
     * <p>
     * Unlike a shaft/branch dig (where skipping a permanently-failed position and honestly reporting
     * complete is correct - some ore just isn't reachable, and that's fine), a permanently-failed
     * staircase cell must never let this report {@code COMPLETE}: per an explicit user requirement,
     * a floor's staircase segment has to actually finish before the next floor's own dig ever starts,
     * since {@link com.dorosz.dropzone.ai.mining.CompanionMiningController} only advances floors on
     * {@code COMPLETE}. A real live report found a floor silently skipped this way once repeated
     * navigation failures on the same cell tripped {@link com.dorosz.dropzone.ai.mining.FailedTargetTracker}'s
     * permanent-failure threshold - the staircase ended up with a genuine, permanent hole. Reporting
     * {@code BLOCKED_BY_RECENT_FAILURE} instead leaves the site legitimately stuck on that floor
     * rather than silently moving on with a hole in it - an acceptable trade now that stuck-recovery
     * digging (see {@code CompanionMiningController.tryDigTowardStuckTarget}) makes a cell actually
     * reaching that threshold rare in the first place.
     */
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
            for (int localForward = 0; localForward < STAIRCASE_SIZE; localForward++) {
                for (int localSide = 0; localSide < STAIRCASE_SIZE; localSide++) {
                    BlockPos pos = staircaseCellPos(site, forward, side, localForward, localSide, y);
                    if (!level.isAreaLoaded(pos, 0)) {
                        return new StaircaseScanResult(TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK, null, null);
                    }
                    BlockState expected = staircaseCellState(site, localForward, localSide, y, material);
                    if (level.getBlockState(pos).equals(expected)) {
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
        }

        return new StaircaseScanResult(
                sawRecentFailure || sawPermanentFailure ? TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE : TunnelGeometry.ScanOutcome.COMPLETE,
                null, null
        );
    }

    /**
     * The closest possible waypoint for any staircase target is the cell directly above it: build
     * order is strictly top-down, so that cell is always already in its own final state by the time
     * this target is offered - if it's air, it's safe to stand on. This is what actually keeps every
     * approach short: it's only ever unsafe when the cell directly above happens to also be solid,
     * which is common for the pillar (solid at every single level) and occasionally happens for a
     * dig-only cell that coincides with the row above's own active tread - real-world-checked via
     * {@code level}, not assumed, since geometry alone can't tell dig-only cells apart from the
     * pillar or predict which ring slot the row above landed on.
     */
    public static BlockPos staircaseApproachWaypoint(WorkSiteMarkerBlockEntity site, Level level, BlockPos target) {
        BlockPos above = target.above(1);
        if (level.getBlockState(above).isAir()) {
            return above;
        }
        return staircaseShaftFallbackWaypoint(site, target);
    }

    /**
     * Falls back to stepping sideways into the shaft when the row directly above a staircase target
     * isn't a safe place to stand (the pillar's own column, always solid, or the rarer coincidence
     * of a dig-only cell sharing a column with the row above's own active tread) - at that floor's
     * own bottom row (always guaranteed already dug, since digging always finishes before that
     * floor's own staircase segment starts building) rather than the target's own height, so it
     * works uniformly for a target anywhere in that floor's segment: both its own chamber height and
     * the gap leading into the next floor below it, which has no shaft of its own at all now that
     * the staircase's own footprint is the only place a floor is ever breached. Comfortably inside
     * {@code MINE_RANGE} even at the far corner of the footprint and the tallest allowed height
     * (worst case {@code sqrt(3^2 + (MAX_HEIGHT-1)^2)} =~ 5.0, and eye height only ever shortens the
     * real distance to a cell at or above floor level). The shaft's own forward span is guaranteed
     * to reach at least as far as the staircase's forward span (shaft depth auto-extends to reach
     * the last branch, which starts immediately past the staircase), so clamping the target's
     * forward offset into the shaft's own valid range never overshoots it.
     */
    private static BlockPos staircaseShaftFallbackWaypoint(WorkSiteMarkerBlockEntity site, BlockPos target) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        int topY = staircaseColumn(site).max().getY();
        int floorIndex = (topY - target.getY()) / (site.height() + FLOOR_GAP);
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
