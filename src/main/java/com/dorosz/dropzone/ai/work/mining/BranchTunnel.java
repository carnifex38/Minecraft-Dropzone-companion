package com.dorosz.dropzone.ai.work.mining;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class BranchTunnel {
    private BranchTunnel() {}

    public static final int BRANCH_DIVIDER_ROWS = 2;
    public static final int FLOOR_DIVIDER_ROWS = 2;

    public static int floorSpacingRows(int boreHeight) {
        return Math.max(1, boreHeight) + FLOOR_DIVIDER_ROWS;
    }

    public static BlockPos floorOrigin(BlockPos origin, int floor, int boreHeight) {
        return origin.below(floor * floorSpacingRows(boreHeight));
    }

    public static Direction branchFacing(Direction trunkFacing, boolean left) {
        return left ? trunkFacing.getCounterClockWise() : trunkFacing.getClockWise();
    }

    public static int branchClearance(boolean left, int boreWidth) {
        return (left ? StripTunnel.leftSpan(boreWidth) : StripTunnel.rightSpan(boreWidth)) + 1;
    }

    public static BlockPos branchOrigin(BlockPos trunkOrigin, Direction trunkFacing, int trunkRow, boolean left, int boreWidth) {
        return trunkOrigin.relative(trunkFacing, trunkRow).relative(branchFacing(trunkFacing, left), branchClearance(left, boreWidth));
    }

    public static List<BlockPos> branchCrossSection(
            BlockPos branchOrigin, Direction trunkFacing, Direction branchFacing, int boreWidth, int boreHeight, int branchProgress
    ) {
        List<BlockPos> cells = new ArrayList<>();
        BlockPos rowOrigin = branchOrigin.relative(branchFacing, branchProgress);
        int height = Math.max(1, boreHeight);
        int leftSpan = StripTunnel.leftSpan(boreWidth);
        int rightSpan = StripTunnel.rightSpan(boreWidth);

        for (int levelUp = 0; levelUp < height; levelUp++) {
            for (int along = -leftSpan; along <= rightSpan; along++) {
                cells.add(rowOrigin.relative(trunkFacing, along).above(levelUp));
            }
        }
        return cells;
    }

    public static int branchSpacingRows(int boreWidth) {
        return Math.max(1, boreWidth) + BRANCH_DIVIDER_ROWS;
    }

    public static int branchAnchorRow(int boreWidth, int branchPairIndex) {
        return branchSpacingRows(boreWidth) * (branchPairIndex + 1);
    }

    public static boolean branchPairFits(int boreWidth, int maxDistance, int branchPairIndex) {
        return branchAnchorRow(boreWidth, branchPairIndex) < Math.max(1, maxDistance);
    }

    public static boolean shaftSide(int floor) {
        return floor % 2 == 0;
    }

    public static BlockPos shaftCenter(BlockPos floorOrigin, Direction trunkFacing, int boreWidth, boolean left) {
        int clearance = branchClearance(left, boreWidth) + 1;
        return floorOrigin.relative(trunkFacing, 1).relative(branchFacing(trunkFacing, left), clearance);
    }

    public static int shaftLevelCount(int boreHeight) {
        return floorSpacingRows(boreHeight) + 1;
    }

    // Walks the 3x3 ring's perimeter in clockwise order starting at the top-left corner, alternating
    // corner/edge/corner/edge the whole way around - a genuine rotation, not just nested-loop enumeration
    // order (which visited the whole left column, then two disconnected middle cells, then the whole right
    // column: consecutive indices could jump clean across the ring instead of stepping to a neighboring
    // cell, so the "spiral" never actually spiraled).
    private static final int[][] RING_OFFSETS = {
            {-1, -1}, {0, -1}, {1, -1},
            {1, 0},
            {1, 1}, {0, 1}, {-1, 1},
            {-1, 0}
    };

    public static List<BlockPos> ringPositions(BlockPos shaftCenter, int levelDown) {
        List<BlockPos> cells = new ArrayList<>();
        BlockPos level = shaftCenter.below(levelDown);
        for (int[] offset : RING_OFFSETS) {
            cells.add(level.offset(offset[0], 0, offset[1]));
        }
        return cells;
    }

    public static List<BlockPos> descentRing(BlockPos shaftCenter, int boreHeight, int levelDown) {
        List<BlockPos> cells = new ArrayList<>();
        int height = Math.max(1, boreHeight);
        for (BlockPos pos : ringPositions(shaftCenter, levelDown)) {
            for (int levelUp = 0; levelUp < height; levelUp++) {
                cells.add(pos.above(levelUp));
            }
        }
        return cells;
    }

    public static BlockPos descentStep(BlockPos shaftCenter, int levelDown) {
        return ringPositions(shaftCenter, levelDown).get(levelDown % 8);
    }

    // RING_OFFSETS' clockwise perimeter walk alternates corner/edge/corner/edge, so corners land on the four
    // even indices and edges on the four odd ones. A corner is not reliably reachable by pathfinding that
    // won't cut across a solid block's corner, so a travel waypoint must always prefer an edge.
    private static final int[] EDGE_RING_INDICES = {1, 3, 5, 7};

    public static BlockPos openRingPosition(BlockPos shaftCenter, int levelDown) {
        int stepIndex = levelDown % 8;
        for (int candidate : EDGE_RING_INDICES) {
            if (candidate != stepIndex) {
                return ringPositions(shaftCenter, levelDown).get(candidate);
            }
        }
        // Unreachable: the step occupies exactly one of the 8 ring indices, so it can only ever match one of
        // the 4 edge candidates above, leaving at least 3 free.
        return ringPositions(shaftCenter, levelDown).get(EDGE_RING_INDICES[0]);
    }
}
