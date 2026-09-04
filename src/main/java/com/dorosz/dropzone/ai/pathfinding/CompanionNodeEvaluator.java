package com.dorosz.dropzone.ai.pathfinding;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;

public class CompanionNodeEvaluator extends WalkNodeEvaluator {

    private static final int[] JUMP_LANDING_DISTANCES = {2, 3};

    private static final int[][] JUMP_DIRECTIONS = {
            {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}
    };

    private final JumpFailureTracker failureTracker = new JumpFailureTracker();

    public JumpFailureTracker failureTracker() {
        return this.failureTracker;
    }

    @Override
    public PathType getPathType(PathfindingContext context, int x, int y, int z) {
        PathType pathType = super.getPathType(context, x, y, z);
        if (pathType == PathType.FENCE && isClosedFenceGate(context, x, y, z)) {
            return PathType.DOOR_WOOD_CLOSED;
        }
        return pathType;
    }

    private boolean isClosedFenceGate(PathfindingContext context, int x, int y, int z) {
        BlockState state = context.getBlockState(new BlockPos(x, y, z));
        return state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN);
    }

    private static boolean isOpenableBarrier(PathType pathType) {
        return pathType == PathType.DOOR_WOOD_CLOSED || pathType == PathType.DOOR_IRON_CLOSED;
    }

    @Override
    public int getNeighbors(Node[] neighbors, Node node) {
        int count = super.getNeighbors(neighbors, node);
        if (!isClimbable(node.x, node.y, node.z)) {
            count = appendGapJumpNeighbors(neighbors, count, node);
        }
        return appendClimbNeighbors(neighbors, count, node);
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

            float malus = this.mob.getPathfindingMalus(landingType);
            if (malus < 0.0F) {
                return null;
            }

            Node candidate = this.getNode(x, y, z);
            if (candidate.closed) {
                return null;
            }
            candidate.type = landingType;
            candidate.costMalus = Math.max(candidate.costMalus, malus);
            return candidate;
        }

        return null;
    }

    private boolean hasGap(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        int steps = Math.max(Math.abs(toX - fromX), Math.abs(toZ - fromZ));
        for (int i = 1; i < steps; i++) {
            int ix = fromX + (toX - fromX) * i / steps;
            int iz = fromZ + (toZ - fromZ) * i / steps;
            PathType pathType = this.getPathType(this.currentContext, ix, fromY, iz);
            if (pathType != PathType.WALKABLE && !isOpenableBarrier(pathType)) {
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
            AABB probe = new AABB(ix, fromY + 1, iz, ix + 1, fromY + 3, iz + 1);
            if (!this.currentContext.level().noCollision(this.mob, probe)) {
                return false;
            }
        }
        return true;
    }

    private int appendClimbNeighbors(Node[] neighbors, int count, Node node) {
        if (count < neighbors.length) {
            Node up = tryClimbCandidate(node, node.x, node.y + 1, node.z);
            if (up != null) {
                neighbors[count++] = up;
            }
        }
        if (count < neighbors.length) {
            Node down = tryClimbCandidate(node, node.x, node.y - 1, node.z);
            if (down != null) {
                neighbors[count++] = down;
            }
        }
        return count;
    }

    @Nullable
    private Node tryClimbCandidate(Node from, int x, int y, int z) {
        if (!isClimbable(x, y, z) || !hasClimbHeadroom(x, y, z)) {
            return null;
        }

        BlockPos fromPos = new BlockPos(from.x, from.y, from.z);
        BlockPos to = new BlockPos(x, y, z);
        if (this.failureTracker.isRecentlyFailed(fromPos, to)) {
            return null;
        }

        float malus = this.mob.getPathfindingMalus(PathType.WALKABLE);
        if (malus < 0.0F) {
            return null;
        }

        Node candidate = this.getNode(x, y, z);
        if (candidate.closed) {
            return null;
        }
        candidate.type = PathType.WALKABLE;
        candidate.costMalus = Math.max(candidate.costMalus, malus);
        return candidate;
    }

    private boolean isClimbable(int x, int y, int z) {
        return this.currentContext.getBlockState(new BlockPos(x, y, z)).is(BlockTags.CLIMBABLE);
    }

    private boolean hasClimbHeadroom(int x, int y, int z) {
        for (int dy = 0; dy < this.entityHeight; dy++) {
            BlockPos pos = new BlockPos(x, y + dy, z);
            BlockState state = this.currentContext.getBlockState(pos);
            if (state.is(BlockTags.CLIMBABLE)) {
                continue;
            }
            if (!state.getCollisionShape(this.currentContext.level(), pos).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
