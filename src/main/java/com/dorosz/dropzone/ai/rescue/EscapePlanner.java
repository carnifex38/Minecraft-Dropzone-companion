package com.dorosz.dropzone.ai.rescue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

public final class EscapePlanner {
    public static final int MAX_PLAN_BLOCKS = 10;
    private static final int MAX_EXPANSIONS = 20000;
    private static final int SEARCH_RADIUS = 14;
    private static final int SEARCH_HEIGHT = 10;
    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    private static final Set<Block> NATURAL_BLOCKS = Set.of(
            Blocks.GRAVEL, Blocks.CLAY, Blocks.MUD, Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK,
            Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.SNOW_BLOCK, Blocks.PACKED_MUD);

    public record DigStep(BlockPos standAt, List<BlockPos> blocks, BlockPos exit) {}

    private record Link(BlockPos from, BlockPos to, List<BlockPos> dug) {}

    private record Queued(BlockPos cell, int cost) {}

    private final Level level;
    private final PocketExplorer explorer;
    private final BlockPos origin;
    private final Set<BlockPos> pocket;
    private final Map<BlockPos, Boolean> exitMemo = new HashMap<>();

    private EscapePlanner(Level level, BlockPos origin, Set<BlockPos> pocket) {
        this.level = level;
        this.explorer = new PocketExplorer(level, Set.of());
        this.origin = origin;
        this.pocket = pocket;
    }

    public static Optional<DigStep> planNextStep(Level level, BlockPos start, Set<BlockPos> pocket) {
        return new EscapePlanner(level, start, pocket).plan();
    }

    public static boolean isNaturalTerrain(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER)
                || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.TERRACOTTA)
                || state.is(Tags.Blocks.ORES) || NATURAL_BLOCKS.contains(state.getBlock());
    }

    public static boolean isSafeToDig(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !isNaturalTerrain(state) || !state.getFluidState().isEmpty()
                || state.getDestroySpeed(level, pos) < 0 || level.getBlockEntity(pos) != null) {
            return false;
        }
        if (level.getBlockState(pos.above()).getBlock() instanceof FallingBlock) {
            return false;
        }
        for (Direction direction : Direction.values()) {
            if (!level.getFluidState(pos.relative(direction)).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private Optional<DigStep> plan() {
        Map<BlockPos, Integer> bestCost = new HashMap<>();
        Map<BlockPos, Link> arrivedBy = new HashMap<>();
        PriorityQueue<Queued> queue = new PriorityQueue<>(Comparator.comparingInt(Queued::cost));
        for (BlockPos cell : this.pocket) {
            bestCost.put(cell, 0);
            queue.add(new Queued(cell, 0));
        }
        int expansions = 0;
        while (!queue.isEmpty() && expansions++ < MAX_EXPANSIONS) {
            Queued current = queue.poll();
            if (current.cost() > bestCost.getOrDefault(current.cell(), Integer.MAX_VALUE)) {
                continue;
            }
            if (!this.pocket.contains(current.cell()) && this.isExit(current.cell())) {
                return this.stepToward(current.cell(), arrivedBy);
            }
            for (Link link : this.linksFrom(current.cell())) {
                int cost = current.cost() + link.dug().size();
                if (cost <= MAX_PLAN_BLOCKS && cost < bestCost.getOrDefault(link.to(), Integer.MAX_VALUE)) {
                    bestCost.put(link.to(), cost);
                    arrivedBy.put(link.to(), link);
                    queue.add(new Queued(link.to(), cost));
                }
            }
        }
        return Optional.empty();
    }

    private Optional<DigStep> stepToward(BlockPos exit, Map<BlockPos, Link> arrivedBy) {
        List<Link> route = new ArrayList<>();
        BlockPos cursor = exit;
        while (arrivedBy.containsKey(cursor)) {
            Link link = arrivedBy.get(cursor);
            route.add(0, link);
            cursor = link.from();
        }
        Set<BlockPos> everythingOnTheRoute = new HashSet<>();
        for (Link link : route) {
            everythingOnTheRoute.addAll(link.dug());
        }
        if (everythingOnTheRoute.isEmpty() || !PocketExplorer.explore(this.level, this.origin, everythingOnTheRoute, cell -> false).escaped()) {
            return Optional.empty();
        }
        BlockPos beyondTheRoute = PocketExplorer.explore(this.level, this.origin, everythingOnTheRoute,
                cell -> !this.pocket.contains(cell) && !isNextToAny(cell, everythingOnTheRoute)).reached();
        for (Link link : route) {
            if (!link.dug().isEmpty()) {
                return Optional.of(new DigStep(link.from(), link.dug(), beyondTheRoute != null ? beyondTheRoute : exit));
            }
        }
        return Optional.empty();
    }

    private static boolean isNextToAny(BlockPos cell, Set<BlockPos> blocks) {
        for (BlockPos block : blocks) {
            if (Math.abs(cell.getX() - block.getX()) <= 1 && Math.abs(cell.getY() - block.getY()) <= 1 && Math.abs(cell.getZ() - block.getZ()) <= 1) {
                return true;
            }
        }
        return false;
    }

    private boolean isExit(BlockPos cell) {
        return this.exitMemo.computeIfAbsent(cell, key -> this.explorer.isStanding(key)
                && PocketExplorer.explore(this.level, key, Set.of(), reached -> false).escaped());
    }

    private List<Link> linksFrom(BlockPos cell) {
        List<Link> links = new ArrayList<>();
        for (BlockPos next : this.explorer.neighbours(cell)) {
            if (this.isInsideSearchBox(next)) {
                links.add(new Link(cell, next, List.of()));
            }
        }
        for (Direction direction : HORIZONTAL) {
            BlockPos beside = cell.relative(direction);
            if (this.explorer.hasFloor(beside.below())) {
                this.addDigLink(links, cell, beside, List.of(beside, beside.above()));
            }
            if (this.explorer.hasFloor(beside)) {
                this.addDigLink(links, cell, beside.above(), List.of(cell.above(2), beside.above(), beside.above(2)));
            }
        }
        return links;
    }

    private void addDigLink(List<Link> links, BlockPos from, BlockPos to, List<BlockPos> neededOpen) {
        if (!this.isInsideSearchBox(to)) {
            return;
        }
        List<BlockPos> toDig = new ArrayList<>(3);
        for (BlockPos needed : neededOpen) {
            if (!this.explorer.isPassable(needed)) {
                if (!isSafeToDig(this.level, needed)) {
                    return;
                }
                toDig.add(needed);
            }
        }
        if (!toDig.isEmpty()) {
            links.add(new Link(from, to, toDig));
        }
    }

    private boolean isInsideSearchBox(BlockPos cell) {
        return Math.abs(cell.getX() - this.origin.getX()) <= SEARCH_RADIUS
                && Math.abs(cell.getZ() - this.origin.getZ()) <= SEARCH_RADIUS
                && Math.abs(cell.getY() - this.origin.getY()) <= SEARCH_HEIGHT;
    }
}
