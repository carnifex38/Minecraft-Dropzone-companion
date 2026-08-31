package com.dorosz.dropzone.ai.pathfinding;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.metrics.MetricCategory;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.BinaryHeap;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.Target;

public class CompanionPathFinder extends PathFinder {
    // A weight of 1.0 keeps the search a true A* (guaranteed shortest path, given the admissible
    // straight-line heuristic below and the real edge costs applied in edgeCost). This was
    // previously 1.5, a "weighted A*" inflation that makes the search greedier and cheaper at the
    // cost of no longer guaranteeing the shortest route - confirmed as a real cause of reported bad
    // routing (climbing a hill or staircase-like terrain formation instead of a short, flat, direct
    // walk to an obviously closer target): an inflated heuristic rewards any move that reduces raw
    // straight-line distance to the goal, even a vertical one, well before the search has explored
    // enough to know the true (longer) walking cost of committing to that direction.
    private static final float HEURISTIC_MULTIPLIER = 1.0F;
    private static final float JUMP_DISTANCE_COST_MULTIPLIER = 4.0F;

    private final Node[] neighbors = new Node[32];
    private final BinaryHeap openSet = new BinaryHeap();
    private final CompanionNodeEvaluator nodeEvaluator;
    private final int maxVisitedNodes;

    public CompanionPathFinder(CompanionNodeEvaluator nodeEvaluator, int maxVisitedNodes) {
        super(nodeEvaluator, maxVisitedNodes);
        this.nodeEvaluator = nodeEvaluator;
        this.maxVisitedNodes = maxVisitedNodes;
    }

    @Override
    @Nullable
    public Path findPath(
            PathNavigationRegion region,
            Mob mob,
            Set<BlockPos> targetPositions,
            float maxRange,
            int accuracy,
            float searchDepthMultiplier
    ) {
        this.openSet.clear();
        this.nodeEvaluator.prepare(region, mob);
        try {
            Node start = this.nodeEvaluator.getStart();
            if (start == null) {
                return null;
            }
            Map<Target, BlockPos> targets = targetPositions.stream().collect(Collectors.toMap(
                    pos -> this.nodeEvaluator.getTarget(pos.getX(), pos.getY(), pos.getZ()),
                    Function.identity()
            ));
            return this.findPath(region.getProfiler(), start, targets, maxRange, accuracy, searchDepthMultiplier);
        } finally {
            this.nodeEvaluator.done();
        }
    }

    @Nullable
    private Path findPath(
            ProfilerFiller profiler,
            Node start,
            Map<Target, BlockPos> targetPositions,
            float maxRange,
            int accuracy,
            float searchDepthMultiplier
    ) {
        profiler.push("find_path");
        profiler.markForCharting(MetricCategory.PATH_FINDING);
        try {
            Set<Target> targets = targetPositions.keySet();
            start.g = 0.0F;
            start.h = this.bestHeuristic(start, targets);
            start.f = start.h;
            this.openSet.clear();
            this.openSet.insert(start);

            Set<Target> reachedTargets = new HashSet<>();
            int visitedNodes = 0;
            int visitLimit = (int) (this.maxVisitedNodes * searchDepthMultiplier);
            while (!this.openSet.isEmpty() && ++visitedNodes < visitLimit) {
                Node current = this.openSet.pop();
                current.closed = true;

                for (Target target : targets) {
                    if (current.distanceManhattan(target) <= accuracy) {
                        target.setReached();
                        reachedTargets.add(target);
                    }
                }
                if (!reachedTargets.isEmpty()) {
                    break;
                }
                if (current.distanceTo(start) >= maxRange) {
                    continue;
                }

                int neighborCount = this.nodeEvaluator.getNeighbors(this.neighbors, current);
                for (int i = 0; i < neighborCount; i++) {
                    Node neighbor = this.neighbors[i];
                    float geometricDistance = current.distanceTo(neighbor);
                    float walkedDistance = current.walkedDistance + geometricDistance;
                    float tentativeCost = current.g + this.edgeCost(current, neighbor, geometricDistance) + neighbor.costMalus;
                    if (walkedDistance >= maxRange || neighbor.inOpenSet() && tentativeCost >= neighbor.g) {
                        continue;
                    }

                    neighbor.cameFrom = current;
                    neighbor.walkedDistance = walkedDistance;
                    neighbor.g = tentativeCost;
                    neighbor.h = this.bestHeuristic(neighbor, targets) * HEURISTIC_MULTIPLIER;
                    if (neighbor.inOpenSet()) {
                        this.openSet.changeCost(neighbor, neighbor.g + neighbor.h);
                    } else {
                        neighbor.f = neighbor.g + neighbor.h;
                        this.openSet.insert(neighbor);
                    }
                }
            }

            Optional<Path> result = !reachedTargets.isEmpty()
                    ? reachedTargets.stream()
                            .map(target -> reconstructPath(target.getBestNode(), targetPositions.get(target), true))
                            .min(Comparator.comparingInt(Path::getNodeCount))
                    : targets.stream()
                            .map(target -> reconstructPath(target.getBestNode(), targetPositions.get(target), false))
                            .min(Comparator.comparingDouble(Path::getDistToTarget).thenComparingInt(Path::getNodeCount));
            return result.orElse(null);
        } finally {
            profiler.pop();
        }
    }

    private float edgeCost(Node first, Node second, float geometricDistance) {
        return isGapJump(first, second) ? geometricDistance * JUMP_DISTANCE_COST_MULTIPLIER : geometricDistance;
    }

    private float bestHeuristic(Node node, Set<Target> targets) {
        float best = Float.MAX_VALUE;
        for (Target target : targets) {
            float heuristic = node.distanceTo(target);
            target.updateBest(heuristic, node);
            best = Math.min(best, heuristic);
        }
        return best;
    }

    private static Path reconstructPath(Node destination, BlockPos targetPosition, boolean reachesTarget) {
        List<Node> nodes = new ArrayList<>();
        Node current = destination;
        nodes.add(current);
        while (current.cameFrom != null) {
            current = current.cameFrom;
            nodes.add(0, current);
        }
        return new Path(nodes, targetPosition, reachesTarget);
    }

    private static boolean isGapJump(Node first, Node second) {
        return Math.max(Math.abs(second.x - first.x), Math.abs(second.z - first.z)) >= 2;
    }
}
