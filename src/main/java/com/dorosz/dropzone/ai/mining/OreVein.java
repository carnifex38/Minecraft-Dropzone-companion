package com.dorosz.dropzone.ai.mining;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class OreVein {
    public static final int MAX_BLOCKS = 64;
    public static final int MAX_SPREAD = 12;

    private OreVein() {}

    public static List<BlockPos> collect(Level level, BlockPos origin) {
        BlockState originState = level.getBlockState(origin);
        if (!OreBlocks.isOre(originState)) {
            return List.of();
        }
        List<BlockPos> vein = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        seen.add(origin);
        frontier.add(origin);
        while (!frontier.isEmpty() && vein.size() < MAX_BLOCKS) {
            BlockPos cell = frontier.poll();
            vein.add(cell);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos next = cell.offset(dx, dy, dz);
                        if (isWithinSpread(origin, next) && level.hasChunkAt(next) && seen.add(next) && joinsTheVein(level, originState, next)) {
                            frontier.add(next);
                        }
                    }
                }
            }
        }
        return List.copyOf(vein);
    }

    private static boolean isWithinSpread(BlockPos origin, BlockPos cell) {
        return Math.abs(cell.getX() - origin.getX()) <= MAX_SPREAD
                && Math.abs(cell.getY() - origin.getY()) <= MAX_SPREAD
                && Math.abs(cell.getZ() - origin.getZ()) <= MAX_SPREAD;
    }

    private static boolean joinsTheVein(Level level, BlockState originState, BlockPos cell) {
        BlockState state = level.getBlockState(cell);
        return OreBlocks.isOre(state) && OreBlocks.belongToTheSameVein(originState.getBlock(), state.getBlock());
    }
}
