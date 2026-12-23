package com.dorosz.dropzone.ai.pathfinding;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.hazard.ZonesToRouteAround;

import it.unimi.dsi.fastutil.longs.Long2BooleanMap;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ClearGround {
    public static final int MEMORY_TICKS = 20;
    public static final int DEEPEST_STEP_DOWN_BESIDE_A_LANE = 1;
    private static final double TALLEST_THING_UNDERFOOT = 0.5D;

    private static final int[][] NEIGHBORS = {
            {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}
    };

    private final Mob mob;
    private final Long2BooleanMap clearByCell = new Long2BooleanOpenHashMap();
    private final BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
    private long rememberedSince = Long.MIN_VALUE;
    @Nullable
    private PathfindingContext context;
    private ZonesToRouteAround dangerZones = ZonesToRouteAround.NONE;

    public ClearGround(Mob mob) {
        this.mob = mob;
    }

    public void startLooking(long tick) {
        if (this.rememberedSince == Long.MIN_VALUE || tick < this.rememberedSince || tick - this.rememberedSince >= MEMORY_TICKS) {
            this.forget();
            this.rememberedSince = tick;
        }
        this.context = new PathfindingContext(this.mob.level(), this.mob);
        this.dangerZones = ZonesToRouteAround.seenBy(this.mob);
    }

    public void stopLooking() {
        this.context = null;
        this.dangerZones = ZonesToRouteAround.NONE;
    }

    public void forget() {
        this.clearByCell.clear();
        this.rememberedSince = Long.MIN_VALUE;
    }

    public boolean isClear(int x, int y, int z) {
        return this.isClearOfBlocks(x, y, z) && !this.dangerZones.closes(x, y, z);
    }

    private boolean isClearOfBlocks(int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        if (this.clearByCell.containsKey(key)) {
            return this.clearByCell.get(key);
        }
        boolean clear = this.isPlainFloorWithHeadroom(x, y, z) && !this.isBesideADeepDrop(x, y, z);
        this.clearByCell.put(key, clear);
        return clear;
    }

    private boolean isPlainFloorWithHeadroom(int x, int y, int z) {
        if (WalkNodeEvaluator.getPathTypeStatic(this.context, this.cell.set(x, y, z)) != PathType.WALKABLE
                || this.context.getPathTypeFromState(x, y + 1, z) != PathType.OPEN) {
            return false;
        }
        BlockState atTheFeet = this.context.getBlockState(this.cell.set(x, y, z));
        if (atTheFeet.is(BlockTags.CLIMBABLE)
                || atTheFeet.is(BlockTags.FENCE_GATES)
                || atTheFeet.is(BlockTags.PRESSURE_PLATES)
                || atTheFeet.is(Blocks.TRIPWIRE)) {
            return false;
        }
        VoxelShape underfoot = atTheFeet.getCollisionShape(this.context.level(), this.cell);
        if (!underfoot.isEmpty() && underfoot.max(Direction.Axis.Y) > TALLEST_THING_UNDERFOOT) {
            return false;
        }
        BlockState atTheHead = this.context.getBlockState(this.cell.set(x, y + 1, z));
        return !atTheHead.is(BlockTags.CLIMBABLE)
                && atTheHead.getCollisionShape(this.context.level(), this.cell).isEmpty();
    }

    private boolean isBesideADeepDrop(int x, int y, int z) {
        for (int[] neighbor : NEIGHBORS) {
            if (this.dropsDeeperThanAStep(x + neighbor[0], y, z + neighbor[1])) {
                return true;
            }
        }
        return false;
    }

    private boolean dropsDeeperThanAStep(int x, int y, int z) {
        for (int down = 0; down <= DEEPEST_STEP_DOWN_BESIDE_A_LANE; down++) {
            if (this.context.getPathTypeFromState(x, y - down, z) != PathType.OPEN) {
                return false;
            }
        }
        PathType landing = this.context.getPathTypeFromState(x, y - DEEPEST_STEP_DOWN_BESIDE_A_LANE - 1, z);
        return landing != PathType.BLOCKED && landing != PathType.LEAVES;
    }
}
