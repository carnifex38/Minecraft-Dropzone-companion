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

public final class QuarryGeometry {
    private QuarryGeometry() {}

    public record RingCell(int forwardOffset, int sideOffset) {}

    public static boolean isRingCell(WorkSiteMarkerBlockEntity site, int forwardOffset, int sideOffset) {
        return forwardOffset == 0 || forwardOffset == site.quarryLength() - 1
                || sideOffset == 0 || sideOffset == site.quarryWidth() - 1;
    }

    public static List<RingCell> ringCells(WorkSiteMarkerBlockEntity site) {
        int length = site.quarryLength();
        int width = site.quarryWidth();
        List<RingCell> cells = new ArrayList<>();
        for (int s = 0; s < width; s++) {
            cells.add(new RingCell(0, s));
        }
        for (int f = 1; f < length; f++) {
            cells.add(new RingCell(f, width - 1));
        }
        for (int s = width - 2; s >= 0; s--) {
            cells.add(new RingCell(length - 1, s));
        }
        for (int f = length - 2; f >= 1; f--) {
            cells.add(new RingCell(f, 0));
        }
        return cells;
    }

    public static RingCell activeRingCell(WorkSiteMarkerBlockEntity site, int layerIndex) {
        List<RingCell> ring = ringCells(site);
        return ring.get(Math.floorMod(layerIndex, ring.size()));
    }

    public static BlockState layerCellState(WorkSiteMarkerBlockEntity site, int layerIndex, int forwardOffset, int sideOffset, Block material) {
        if (!isRingCell(site, forwardOffset, sideOffset)) {
            return Blocks.AIR.defaultBlockState();
        }
        RingCell active = activeRingCell(site, layerIndex);
        if (active.forwardOffset() == forwardOffset && active.sideOffset() == sideOffset) {
            return material.defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    public static TunnelGeometry.Bounds bounds(WorkSiteMarkerBlockEntity site) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = TunnelGeometry.origin(site);
        BlockPos corner2 = origin.relative(forward, site.quarryLength() - 1)
                .relative(side, site.quarryWidth() - 1)
                .below(site.quarryDepth() - 1);
        return TunnelGeometry.Bounds.of(origin, corner2);
    }

    public static boolean contains(WorkSiteMarkerBlockEntity site, BlockPos pos) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = TunnelGeometry.origin(site);

        int dx = pos.getX() - origin.getX();
        int dy = pos.getY() - origin.getY();
        int dz = pos.getZ() - origin.getZ();

        int f = dx * forward.getStepX() + dy * forward.getStepY() + dz * forward.getStepZ();
        int s = dx * side.getStepX() + dy * side.getStepY() + dz * side.getStepZ();

        return f >= 0 && f < site.quarryLength()
                && s >= 0 && s < site.quarryWidth()
                && dy <= 0 && dy > -site.quarryDepth();
    }

    public static BlockPos staircaseApproachWaypoint(WorkSiteMarkerBlockEntity site, BlockPos target) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = TunnelGeometry.origin(site);

        int dx = target.getX() - origin.getX();
        int dy = target.getY() - origin.getY();
        int dz = target.getZ() - origin.getZ();
        int f = dx * forward.getStepX() + dy * forward.getStepY() + dz * forward.getStepZ();
        int s = dx * side.getStepX() + dy * side.getStepY() + dz * side.getStepZ();

        int forwardStep = f == 0 ? 1 : (f == site.quarryLength() - 1 ? -1 : 0);
        int sideStep = s == 0 ? 1 : (s == site.quarryWidth() - 1 ? -1 : 0);

        return target.relative(forward, forwardStep).relative(side, sideStep);
    }

    public static BlockPos approachWaypoint(WorkSiteMarkerBlockEntity site, Level level, BlockPos target) {
        for (int dy = 1; dy <= 3; dy++) {
            BlockPos candidate = target.above(dy);
            if (level.getBlockState(candidate).isAir()) {
                return candidate;
            }
        }
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        for (Direction horizontal : new Direction[] {forward, forward.getOpposite(), side, side.getOpposite()}) {
            BlockPos candidate = target.above().relative(horizontal);
            if (level.getBlockState(candidate).isAir()) {
                return candidate;
            }
        }
        return target;
    }

    private static int layerY(WorkSiteMarkerBlockEntity site, int layerIndex) {
        return TunnelGeometry.origin(site).getY() - layerIndex;
    }

    private static BlockPos cellPos(BlockPos origin, Direction forward, Direction side, int forwardOffset, int sideOffset, int y) {
        BlockPos xz = origin.relative(forward, forwardOffset).relative(side, sideOffset);
        return new BlockPos(xz.getX(), y, xz.getZ());
    }

    public static TunnelGeometry.ScanResult findNextUnclearedLayerPosition(
            WorkSiteMarkerBlockEntity site, int layerIndex, Level level, BlockPos companionPos,
            Predicate<BlockPos> isPermanentlyFailed, Predicate<BlockPos> isRecentlyFailed
    ) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = TunnelGeometry.origin(site);
        int y = layerY(site, layerIndex);
        boolean sawRecentFailure = false;
        boolean sawPermanentFailure = false;

        BlockPos nearest = null;
        double nearestDistSqr = Double.MAX_VALUE;
        for (int f = 0; f < site.quarryLength(); f++) {
            for (int s = 0; s < site.quarryWidth(); s++) {
                BlockPos pos = cellPos(origin, forward, side, f, s, y);
                if (!level.isAreaLoaded(pos, 0)) {
                    return new TunnelGeometry.ScanResult(TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK, null);
                }
                BlockState state = level.getBlockState(pos);
                if (state.isAir() || !state.getFluidState().isEmpty()) {
                    continue;
                }
                if (state.getDestroySpeed(level, pos) < 0) {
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
                    nearest = pos.immutable();
                    nearestDistSqr = distSqr;
                }
            }
        }
        if (nearest != null) {
            return new TunnelGeometry.ScanResult(TunnelGeometry.ScanOutcome.FOUND, nearest);
        }
        return new TunnelGeometry.ScanResult(
                sawRecentFailure || sawPermanentFailure ? TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE : TunnelGeometry.ScanOutcome.COMPLETE, null
        );
    }

    public record StaircaseScanResult(TunnelGeometry.ScanOutcome outcome, @Nullable BlockPos pos, @Nullable BlockState expectedState) {}

    public static StaircaseScanResult findNextIncompleteStaircaseCellForLayer(
            WorkSiteMarkerBlockEntity site, int layerIndex, Level level, Block material,
            Predicate<BlockPos> isPermanentlyFailed, Predicate<BlockPos> isRecentlyFailed
    ) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = TunnelGeometry.origin(site);
        int y = layerY(site, layerIndex);
        RingCell active = activeRingCell(site, layerIndex);
        BlockPos pos = cellPos(origin, forward, side, active.forwardOffset(), active.sideOffset(), y);

        if (!level.isAreaLoaded(pos, 0)) {
            return new StaircaseScanResult(TunnelGeometry.ScanOutcome.BLOCKED_BY_UNLOADED_CHUNK, null, null);
        }
        BlockState expected = material.defaultBlockState();
        BlockState current = level.getBlockState(pos);
        if (current.equals(expected)) {
            return new StaircaseScanResult(TunnelGeometry.ScanOutcome.COMPLETE, null, null);
        }
        if (!current.isAir() && current.getDestroySpeed(level, pos) < 0) {
            return new StaircaseScanResult(TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE, null, null);
        }
        if (isPermanentlyFailed.test(pos) || isRecentlyFailed.test(pos)) {
            return new StaircaseScanResult(TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE, null, null);
        }
        return new StaircaseScanResult(TunnelGeometry.ScanOutcome.FOUND, pos, expected);
    }

    public enum PieceType {
        CORE,
        STAIRCASE
    }

    public record Piece(TunnelGeometry.Bounds bounds, PieceType type) {}

    public static List<Piece> compute(WorkSiteMarkerBlockEntity site) {
        List<Piece> pieces = new ArrayList<>();
        pieces.add(new Piece(coreBounds(site), PieceType.CORE));
        pieces.add(new Piece(wallBoundsAtForward(site, 0), PieceType.STAIRCASE));
        pieces.add(new Piece(wallBoundsAtForward(site, site.quarryLength() - 1), PieceType.STAIRCASE));
        pieces.add(new Piece(wallBoundsAtSide(site, 0), PieceType.STAIRCASE));
        pieces.add(new Piece(wallBoundsAtSide(site, site.quarryWidth() - 1), PieceType.STAIRCASE));
        return pieces;
    }

    private static TunnelGeometry.Bounds coreBounds(WorkSiteMarkerBlockEntity site) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = TunnelGeometry.origin(site);
        BlockPos corner1 = origin.relative(forward, 1).relative(side, 1);
        BlockPos corner2 = origin.relative(forward, site.quarryLength() - 2)
                .relative(side, site.quarryWidth() - 2)
                .below(site.quarryDepth() - 1);
        return TunnelGeometry.Bounds.of(corner1, corner2);
    }

    private static TunnelGeometry.Bounds wallBoundsAtForward(WorkSiteMarkerBlockEntity site, int forwardOffset) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = TunnelGeometry.origin(site);
        BlockPos corner1 = origin.relative(forward, forwardOffset);
        BlockPos corner2 = corner1.relative(side, site.quarryWidth() - 1).below(site.quarryDepth() - 1);
        return TunnelGeometry.Bounds.of(corner1, corner2);
    }

    private static TunnelGeometry.Bounds wallBoundsAtSide(WorkSiteMarkerBlockEntity site, int sideOffset) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = TunnelGeometry.origin(site);
        BlockPos corner1 = origin.relative(side, sideOffset);
        BlockPos corner2 = corner1.relative(forward, site.quarryLength() - 1).below(site.quarryDepth() - 1);
        return TunnelGeometry.Bounds.of(corner1, corner2);
    }
}
