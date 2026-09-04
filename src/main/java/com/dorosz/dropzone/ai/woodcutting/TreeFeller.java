package com.dorosz.dropzone.ai.woodcutting;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class TreeFeller {
    private TreeFeller() {}

    public static final int MAX_LOGS_PER_TREE = 128;
    private static final int MAX_HORIZONTAL_REACH = 8;
    private static final int MAX_DESCENT = 32;
    private static final int MAX_HEIGHT_ABOVE_BASE = 40;
    private static final int MAX_DEPTH_BELOW_BASE = 2;

    public record Plan(Block species, List<BlockPos> logsBottomUp, List<BlockPos> groundedBases) {}

    public static Plan plan(Level level, BlockPos start) {
        Block species = level.getBlockState(start).getBlock();
        BlockPos base = descendToBase(level, start, species);

        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        List<BlockPos> logs = new ArrayList<>();
        visited.add(base);
        frontier.add(base);
        while (!frontier.isEmpty() && logs.size() < MAX_LOGS_PER_TREE) {
            BlockPos current = frontier.poll();
            logs.add(current);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        BlockPos neighbor = current.offset(dx, dy, dz);
                        if (visited.contains(neighbor) || !isWithinTreeBounds(base, neighbor)) {
                            continue;
                        }
                        if (!level.isAreaLoaded(neighbor, 0) || level.getBlockState(neighbor).getBlock() != species) {
                            continue;
                        }
                        visited.add(neighbor);
                        frontier.add(neighbor);
                    }
                }
            }
        }

        logs.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingDouble(pos -> pos.distSqr(base)));

        List<BlockPos> groundedBases = new ArrayList<>();
        for (BlockPos log : logs) {
            BlockPos below = log.below();
            if (!level.isAreaLoaded(below, 0)) {
                continue;
            }
            BlockState belowState = level.getBlockState(below);
            if (!belowState.isAir() && !belowState.is(BlockTags.LOGS)) {
                groundedBases.add(log);
            }
        }
        return new Plan(species, logs, groundedBases);
    }

    private static BlockPos descendToBase(Level level, BlockPos start, Block species) {
        BlockPos base = start;
        for (int step = 0; step < MAX_DESCENT; step++) {
            BlockPos below = base.below();
            if (!level.isAreaLoaded(below, 0) || level.getBlockState(below).getBlock() != species) {
                return base;
            }
            base = below;
        }
        return base;
    }

    private static boolean isWithinTreeBounds(BlockPos base, BlockPos candidate) {
        int dy = candidate.getY() - base.getY();
        return Math.abs(candidate.getX() - base.getX()) <= MAX_HORIZONTAL_REACH
                && Math.abs(candidate.getZ() - base.getZ()) <= MAX_HORIZONTAL_REACH
                && dy >= -MAX_DEPTH_BELOW_BASE
                && dy <= MAX_HEIGHT_ABOVE_BASE;
    }
}
