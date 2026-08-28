package com.dorosz.dropzone.ai.pathfinding;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

public class CompanionNodeEvaluator extends WalkNodeEvaluator {

    private static final int[] JUMP_LANDING_DISTANCES = {2, 3};

    private static final int[][] JUMP_DIRECTIONS = {
            {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}
    };

    private static final float JUMP_EXTRA_MALUS_PER_BLOCK = 3.0F;

    private final JumpFailureTracker failureTracker = new JumpFailureTracker();

    public JumpFailureTracker failureTracker() {
        return this.failureTracker;
    }

    @Override
    public int getNeighbors(Node[] neighbors, Node node) {
        int count = super.getNeighbors(neighbors, node);
        return appendGapJumpNeighbors(neighbors, count, node);
    }

    private int appendGapJumpNeighbors(Node[] neighbors, int count, Node node) {
        for (int[] direction : JUMP_DIRECTIONS) {
            for (int distance : JUMP_LANDING_DISTANCES) {
                if (count >= neighbors.length) {
                    return count;
                }
                int x = node.x + direction[0] * distance;
                int z = node.z + direction[1] * distance;
                Node candidate = tryGapJumpCandidate(node, x, z);
                if (candidate != null) {
                    neighbors[count++] = candidate;
                }
            }
        }
        return count;
    }

    @Nullable
    private Node tryGapJumpCandidate(Node from, int x, int z) {

        if (!hasGap(from.x, from.y, from.z, x, from.y, z)) {
            return null;
        }
        if (!isArcRoughlyClear(from.x, from.y, from.z, x, from.y, z)) {
            return null;
        }

        BlockPos fromPos = new BlockPos(from.x, from.y, from.z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int maxDrop = this.mob.getMaxFallDistance();
        for (int dy = 0; dy <= maxDrop; dy++) {
            int y = from.y - dy;
            PathType landingType = getPathTypeStatic(this.currentContext, pos.set(x, y, z));
            if (landingType == PathType.OPEN) {
                continue;
            }

            if (landingType != PathType.WALKABLE) {
                return null;
            }

            BlockPos to = new BlockPos(x, y, z);
            if (this.failureTracker.isRecentlyFailed(fromPos, to)) {
                return null;
            }

            double dx = x - from.x;
            double dz = z - from.z;
            double realDistance = Math.sqrt(dx * dx + dz * dz + (double) dy * dy);
            float malus = this.mob.getPathfindingMalus(landingType) + JUMP_EXTRA_MALUS_PER_BLOCK * (float) realDistance;
            if (malus < 0.0F) {
                return null;
            }

            Node candidate = new Node(x, y, z);
            candidate.type = landingType;
            candidate.costMalus = malus;
            return candidate;
        }

        return null;
    }

    private boolean hasGap(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        int steps = Math.max(Math.abs(toX - fromX), Math.abs(toZ - fromZ));
        for (int i = 1; i < steps; i++) {
            int ix = fromX + (toX - fromX) * i / steps;
            int iz = fromZ + (toZ - fromZ) * i / steps;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(ix, fromY, iz);
            if (getPathTypeStatic(this.currentContext, pos) != PathType.WALKABLE) {
                return true;
            }
        }
        return false;
    }

    private boolean isArcRoughlyClear(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        int steps = Math.max(Math.abs(toX - fromX), Math.abs(toZ - fromZ));
        for (int i = 1; i < steps; i++) {
            int ix = fromX + (toX - fromX) * i / steps;
            int iz = fromZ + (toZ - fromZ) * i / steps;
            for (int dy = 1; dy <= 2; dy++) {
                BlockPos p = new BlockPos(ix, fromY + dy, iz);
                if (!this.currentContext.getBlockState(p).getCollisionShape(this.currentContext.level(), p).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }
}
