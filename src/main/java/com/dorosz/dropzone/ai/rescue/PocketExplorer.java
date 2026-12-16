package com.dorosz.dropzone.ai.rescue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PocketExplorer {
    public static final int MAX_CELLS = 500;
    private static final int MAX_FALL_BLOCKS = 3;
    private static final double WALK_OVER_HEIGHT = 0.6D;
    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    public record Result(Set<BlockPos> cells, boolean escaped, @Nullable BlockPos reached) {}

    private final Level level;
    private final Set<BlockPos> removed;

    public PocketExplorer(Level level, Set<BlockPos> removed) {
        this.level = level;
        this.removed = removed;
    }

    public static Result explore(Level level, BlockPos start, Set<BlockPos> removed, Predicate<BlockPos> reachesDestination) {
        return new PocketExplorer(level, removed).run(start.immutable(), reachesDestination);
    }

    private Result run(BlockPos start, Predicate<BlockPos> reachesDestination) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        seen.add(start);
        frontier.add(start);
        while (!frontier.isEmpty()) {
            BlockPos cell = frontier.poll();
            if (seen.size() >= MAX_CELLS || !this.level.hasChunkAt(cell) || reachesDestination.test(cell)) {
                return new Result(seen, true, reachesDestination.test(cell) ? cell : null);
            }
            for (BlockPos next : this.neighbours(cell)) {
                if (seen.add(next)) {
                    frontier.add(next);
                }
            }
        }
        return new Result(seen, false, null);
    }

    public List<BlockPos> neighbours(BlockPos cell) {
        List<BlockPos> result = new ArrayList<>(10);
        if (this.isWater(cell) || this.isClimbable(cell)) {
            BlockPos above = cell.above();
            BlockPos below = cell.below();
            if (this.isPassable(above)) {
                result.add(above);
            }
            if (this.isPassable(below)) {
                result.add(below);
            }
        }
        boolean roomToJump = this.isPassable(cell.above(2));
        for (Direction direction : HORIZONTAL) {
            BlockPos beside = cell.relative(direction);
            if (this.isStanding(beside)) {
                result.add(beside);
                continue;
            }
            if (this.isPassable(beside) && this.isPassable(beside.above())) {
                for (int fall = 1; fall <= MAX_FALL_BLOCKS; fall++) {
                    BlockPos landing = beside.below(fall);
                    if (!this.isPassable(landing)) {
                        break;
                    }
                    if (this.isStanding(landing)) {
                        result.add(landing);
                        break;
                    }
                }
            }
            if (roomToJump && this.hasFloor(beside) && this.isPassable(beside.above()) && this.isPassable(beside.above(2))) {
                result.add(beside.above());
            }
        }
        return result;
    }

    public boolean isStanding(BlockPos pos) {
        return this.isPassable(pos) && this.isPassable(pos.above())
                && (this.hasFloor(pos.below()) || this.isWater(pos) || this.isClimbable(pos));
    }

    public boolean hasFloor(BlockPos pos) {
        if (this.removed.contains(pos) || this.level.isOutsideBuildHeight(pos)) {
            return false;
        }
        BlockState state = this.level.getBlockState(pos);
        return !state.getCollisionShape(this.level, pos).isEmpty() || state.getFluidState().is(FluidTags.WATER);
    }

    public boolean isPassable(BlockPos pos) {
        if (this.level.isOutsideBuildHeight(pos)) {
            return false;
        }
        if (this.removed.contains(pos)) {
            return true;
        }
        BlockState state = this.level.getBlockState(pos);
        if (state.getFluidState().is(FluidTags.LAVA)) {
            return false;
        }
        if (state.is(BlockTags.DOORS) || state.is(BlockTags.FENCE_GATES) || state.is(BlockTags.CLIMBABLE)) {
            return true;
        }
        VoxelShape shape = state.getCollisionShape(this.level, pos);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) <= WALK_OVER_HEIGHT;
    }

    private boolean isWater(BlockPos pos) {
        return !this.removed.contains(pos) && this.level.getFluidState(pos).is(FluidTags.WATER);
    }

    private boolean isClimbable(BlockPos pos) {
        return !this.removed.contains(pos) && this.level.getBlockState(pos).is(BlockTags.CLIMBABLE);
    }
}
