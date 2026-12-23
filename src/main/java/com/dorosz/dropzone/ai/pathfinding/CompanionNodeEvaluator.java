package com.dorosz.dropzone.ai.pathfinding;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.hazard.ZonesToRouteAround;

import it.unimi.dsi.fastutil.longs.Long2BooleanMap;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;

public class CompanionNodeEvaluator extends WalkNodeEvaluator {

    private static final int[] JUMP_LANDING_DISTANCES = {2, 3};
    private static final int[] SWIM_RISES = {1, -1};
    private static final int CELLS_ABOVE_ITS_FEET_A_JUMPING_BODY_PASSES_THROUGH = 3;

    private static final int[][] JUMP_DIRECTIONS = {
            {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}
    };

    private final JumpFailureTracker failureTracker = new JumpFailureTracker();
    private final Long2BooleanMap arcClearanceByColumn = new Long2BooleanOpenHashMap();
    private final Long2BooleanMap submergedByCell = new Long2BooleanOpenHashMap();
    private float blocksOnOneBreath;
    private ZonesToRouteAround dangerZones = ZonesToRouteAround.NONE;
    private boolean swimsForAir;
    private boolean fillingPathTypeCache;
    private int uncachedPathTypeLookups;
    private int arcCollisionChecks;

    public JumpFailureTracker failureTracker() {
        return this.failureTracker;
    }

    public int uncachedPathTypeLookups() {
        return this.uncachedPathTypeLookups;
    }

    public int arcCollisionChecks() {
        return this.arcCollisionChecks;
    }

    public float blocksOnOneBreath() {
        return this.blocksOnOneBreath;
    }

    public boolean isSubmerged(Node node) {
        if (node.type != PathType.WATER) {
            return false;
        }
        long key = BlockPos.asLong(node.x, node.y, node.z);
        if (this.submergedByCell.containsKey(key)) {
            return this.submergedByCell.get(key);
        }
        boolean submerged = CompanionSwimming.isSubmergedCell(this.currentContext.level(), new BlockPos(node.x, node.y, node.z));
        this.submergedByCell.put(key, submerged);
        return submerged;
    }

    @Override
    public void prepare(PathNavigationRegion level, Mob mob) {
        super.prepare(level, mob);
        this.uncachedPathTypeLookups = 0;
        this.arcCollisionChecks = 0;
        this.blocksOnOneBreath = CompanionSwimming.blocksOnOneBreath(
                mob.getAirSupply(), this.swimsForAir || mob.canBreatheUnderwater() || MobEffectUtil.hasWaterBreathing(mob));
        this.dangerZones = ZonesToRouteAround.seenBy(mob);
    }

    public void setSwimsForAir(boolean swimsForAir) {
        this.swimsForAir = swimsForAir;
    }

    @Override
    public void done() {
        this.arcClearanceByColumn.clear();
        this.submergedByCell.clear();
        this.dangerZones = ZonesToRouteAround.NONE;
        super.done();
    }

    @Override
    public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob) {
        this.fillingPathTypeCache = true;
        try {
            return super.getPathTypeOfMob(context, x, y, z, mob);
        } finally {
            this.fillingPathTypeCache = false;
        }
    }

    @Override
    public PathType getPathType(PathfindingContext context, int x, int y, int z) {
        if (!this.fillingPathTypeCache) {
            this.uncachedPathTypeLookups++;
        }
        PathType pathType = super.getPathType(context, x, y, z);
        if (pathType != PathType.OPEN && isAirWithOnlyATrackUnderIt(context, x, y, z)) {
            return PathType.OPEN;
        }
        if (pathType == PathType.FENCE && isClosedFenceGate(context, x, y, z)) {
            return PathType.DOOR_WOOD_CLOSED;
        }
        if (pathType == PathType.WATER && CompanionSwimming.isHazardousWater(context.level(), new BlockPos(x, y, z))) {
            return PathType.DAMAGE_OTHER;
        }
        if (pathType != PathType.BLOCKED && !this.dangerZones.isEmpty() && this.dangerZones.closes(x, y, z)) {
            return PathType.DAMAGE_OTHER;
        }
        return pathType;
    }

    private static boolean isAirWithOnlyATrackUnderIt(PathfindingContext context, int x, int y, int z) {
        return context.getPathTypeFromState(x, y - 1, z) == PathType.RAIL && context.getPathTypeFromState(x, y, z) == PathType.OPEN;
    }

    private boolean isClosedFenceGate(PathfindingContext context, int x, int y, int z) {
        BlockState state = context.getBlockState(new BlockPos(x, y, z));
        return state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN);
    }

    private static boolean isWalkableOrDoor(PathType pathType) {
        return pathType == PathType.WALKABLE
                || pathType == PathType.WALKABLE_DOOR
                || pathType == PathType.DOOR_OPEN
                || pathType == PathType.DOOR_WOOD_CLOSED
                || pathType == PathType.DOOR_IRON_CLOSED;
    }

    @Override
    public Node getStart() {
        if (!this.mob.onGround() && this.mob.onClimbable()) {
            Node node = this.getNode(this.mob.blockPosition());
            node.type = PathType.WALKABLE;
            node.costMalus = this.mob.getPathfindingMalus(PathType.WALKABLE);
            return node;
        }
        BlockPos feet = this.mob.blockPosition();
        if (this.canFloat() && CompanionSwimming.isSubmergedCell(this.currentContext.level(), feet)) {
            return this.getStartNode(feet);
        }
        return super.getStart();
    }

    @Override
    protected double getFloorLevel(BlockPos pos) {
        if (this.currentContext.getBlockState(pos).is(BlockTags.CLIMBABLE)) {
            return pos.getY();
        }
        return super.getFloorLevel(pos);
    }

    @Override
    public int getNeighbors(Node[] neighbors, Node node) {
        int count = super.getNeighbors(neighbors, node);
        boolean onClimbable = isClimbable(node.x, node.y, node.z);
        boolean inWater = this.isWater(node.x, node.y, node.z);
        if (!onClimbable && !inWater) {
            count = appendGapJumpNeighbors(neighbors, count, node);
        }
        count = appendClimbNeighbors(neighbors, count, node);
        count = appendClimbEntryNeighbors(neighbors, count, node, onClimbable);
        if (inWater) {
            count = appendSwimNeighbors(neighbors, count, node);
        }
        chargeForSubmergedNeighbors(neighbors, count);
        return count;
    }

    @Override
    protected boolean isDiagonalValid(Node root, @Nullable Node xNode, @Nullable Node zNode) {
        return !this.isHeldOnlyByAClimbable(root) && super.isDiagonalValid(root, xNode, zNode);
    }

    private boolean isHeldOnlyByAClimbable(Node node) {
        return isClimbable(node.x, node.y, node.z)
                && (isClimbable(node.x, node.y - 1, node.z) || hasNoCollision(node.x, node.y - 1, node.z));
    }

    private int appendSwimNeighbors(Node[] neighbors, int count, Node node) {
        for (int rise : SWIM_RISES) {
            if (count >= neighbors.length) {
                return count;
            }
            Node candidate = trySwimCandidate(node.x, node.y + rise, node.z);
            if (candidate != null) {
                neighbors[count++] = candidate;
            }
        }
        return count;
    }

    @Nullable
    private Node trySwimCandidate(int x, int y, int z) {
        if (!this.isWater(x, y, z) || this.getCachedPathType(x, y, z) != PathType.WATER) {
            return null;
        }
        float malus = this.mob.getPathfindingMalus(PathType.WATER);
        if (malus < 0.0F) {
            return null;
        }
        Node candidate = this.getNode(x, y, z);
        if (candidate.closed) {
            return null;
        }
        candidate.type = PathType.WATER;
        candidate.costMalus = Math.max(candidate.costMalus, malus);
        return candidate;
    }

    private void chargeForSubmergedNeighbors(Node[] neighbors, int count) {
        float submergedMalus = this.mob.getPathfindingMalus(PathType.WATER) + CompanionSwimming.SUBMERGED_EXTRA_COST;
        for (int index = 0; index < count; index++) {
            Node neighbor = neighbors[index];
            if (neighbor.costMalus < submergedMalus && this.isSubmerged(neighbor)) {
                neighbor.costMalus = submergedMalus;
            }
        }
    }

    private boolean isWater(int x, int y, int z) {
        return CompanionSwimming.isWater(this.currentContext.level(), new BlockPos(x, y, z));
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
        if (!hasGap(from.x, from.y, from.z, x, z)) {
            return null;
        }
        Node landing = findLanding(from, x, z);
        if (landing == null || !isArcRoughlyClear(from.x, from.y, from.z, x, z) || !hasBodyRoomBesideEveryDiagonalStep(from, landing)) {
            return null;
        }
        return landing;
    }

    private boolean hasBodyRoomBesideEveryDiagonalStep(Node from, Node landing) {
        int stepX = Integer.signum(landing.x - from.x);
        int stepZ = Integer.signum(landing.z - from.z);
        if (stepX == 0 || stepZ == 0) {
            return true;
        }
        int steps = Math.abs(landing.x - from.x);
        for (int step = 0; step < steps; step++) {
            int x = from.x + stepX * step;
            int z = from.z + stepZ * step;
            int lowestFeet = step == steps - 1 ? landing.y : from.y;
            for (int y = lowestFeet; y < from.y + CELLS_ABOVE_ITS_FEET_A_JUMPING_BODY_PASSES_THROUGH; y++) {
                if (!hasNoCollision(x + stepX, y, z) || !hasNoCollision(x, y, z + stepZ)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Nullable
    private Node findLanding(Node from, int x, int z) {
        BlockPos fromPos = new BlockPos(from.x, from.y, from.z);
        int maxDrop = this.mob.getMaxFallDistance();
        for (int dy = 0; dy <= maxDrop; dy++) {
            int y = from.y - dy;
            PathType landingType = this.getCachedPathType(x, y, z);
            if (landingType == PathType.OPEN) {
                continue;
            }
            if (landingType != PathType.WALKABLE) {
                return null;
            }
            if (this.failureTracker.isRecentlyFailed(fromPos, new BlockPos(x, y, z))) {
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

    private boolean hasGap(int fromX, int fromY, int fromZ, int toX, int toZ) {
        int steps = Math.max(Math.abs(toX - fromX), Math.abs(toZ - fromZ));
        for (int i = 1; i < steps; i++) {
            int ix = fromX + (toX - fromX) * i / steps;
            int iz = fromZ + (toZ - fromZ) * i / steps;
            if (!isWalkableOrDoor(this.getCachedPathType(ix, fromY, iz))) {
                return true;
            }
        }
        return false;
    }

    private boolean isArcRoughlyClear(int fromX, int fromY, int fromZ, int toX, int toZ) {
        int steps = Math.max(Math.abs(toX - fromX), Math.abs(toZ - fromZ));
        for (int i = 0; i < steps; i++) {
            int ix = fromX + (toX - fromX) * i / steps;
            int iz = fromZ + (toZ - fromZ) * i / steps;
            if (!this.isColumnClearForArc(ix, fromY, iz)) {
                return false;
            }
        }
        return true;
    }

    private boolean isColumnClearForArc(int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        if (this.arcClearanceByColumn.containsKey(key)) {
            return this.arcClearanceByColumn.get(key);
        }
        this.arcCollisionChecks++;
        AABB probe = new AABB(x, y + 1, z, x + 1, y + 3, z + 1);
        boolean clear = this.currentContext.level().noCollision(this.mob, probe);
        this.arcClearanceByColumn.put(key, clear);
        return clear;
    }

    private int appendClimbNeighbors(Node[] neighbors, int count, Node node) {
        if (count < neighbors.length) {
            Node up = tryClimbCandidate(node, node.x, node.y + 1, node.z);
            if (up != null) {
                neighbors[count++] = up;
            }
        }
        if (count < neighbors.length && isDescendable(node.x, node.y - 1, node.z)) {
            Node down = tryClimbCandidate(node, node.x, node.y - 1, node.z);
            if (down != null) {
                neighbors[count++] = down;
            }
        }
        return count;
    }

    private int appendClimbEntryNeighbors(Node[] neighbors, int count, Node node, boolean fromClimbable) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (count >= neighbors.length) {
                return count;
            }
            Node entry = tryClimbEntryCandidate(node, node.x + direction.getStepX(), node.z + direction.getStepZ(), fromClimbable);
            if (entry != null) {
                neighbors[count++] = entry;
            }
        }
        return count;
    }

    @Nullable
    private Node tryClimbEntryCandidate(Node from, int x, int z, boolean fromClimbable) {
        if (this.getCachedPathType(x, from.y, z) != PathType.OPEN) {
            return null;
        }
        if (isDescendable(x, from.y, z)) {
            return tryClimbCandidate(from, x, from.y, z);
        }
        if (!fromClimbable && isDescendable(x, from.y - 1, z)) {
            return tryClimbCandidate(from, x, from.y - 1, z);
        }
        if (!fromClimbable && isDescendable(x, from.y + 1, z) && hasRoomToLeapUp(from, x, z)) {
            return tryClimbCandidate(from, x, from.y + 1, z);
        }
        return null;
    }

    private boolean hasRoomToLeapUp(Node from, int x, int z) {
        BlockPos ground = new BlockPos(from.x, from.y - 1, from.z);
        if (!this.currentContext.getBlockState(ground).isFaceSturdy(this.currentContext.level(), ground, Direction.UP)) {
            return false;
        }
        for (int rise = this.entityHeight; rise <= this.entityHeight + 1; rise++) {
            if (!hasNoCollision(from.x, from.y + rise, from.z)) {
                return false;
            }
        }
        return hasNoCollision(x, from.y + 1 + this.entityHeight, z);
    }

    private boolean hasNoCollision(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        return this.currentContext.getBlockState(pos).getCollisionShape(this.currentContext.level(), pos).isEmpty();
    }

    private boolean isDescendable(int x, int y, int z) {
        BlockState state = this.currentContext.getBlockState(new BlockPos(x, y, z));
        return state.is(BlockTags.CLIMBABLE) && !(state.getBlock() instanceof ScaffoldingBlock);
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
