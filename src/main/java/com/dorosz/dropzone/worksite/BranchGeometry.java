package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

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
