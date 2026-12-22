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

import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;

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
    public static final float NAVIGATION_HEURISTIC_WEIGHT = 1.0F;
    public static final float PROBE_HEURISTIC_WEIGHT = 1.5F;
    private static final float JUMP_DISTANCE_COST_MULTIPLIER = 4.0F;

    private final Node[] neighbors = new Node[32];
    private final BinaryHeap openSet = new BinaryHeap();
    private final Long2FloatMap blocksSwumOnOneBreath = new Long2FloatOpenHashMap();
    private final CompanionNodeEvaluator nodeEvaluator;
    private final int maxVisitedNodes;
    private float heuristicWeight = NAVIGATION_HEURISTIC_WEIGHT;
    private int lastVisitedNodes;

    public CompanionPathFinder(CompanionNodeEvaluator nodeEvaluator, int maxVisitedNodes) {
        super(nodeEvaluator, maxVisitedNodes);
        this.nodeEvaluator = nodeEvaluator;
        this.maxVisitedNodes = maxVisitedNodes;
    }

    public int maxVisitedNodes() {
        return this.maxVisitedNodes;
    }

    public void setHeuristicWeight(float heuristicWeight) {
        this.heuristicWeight = heuristicWeight;
    }

    public int lastVisitedNodes() {
        return this.lastVisitedNodes;
    }

    public void resetLastVisitedNodes() {
        this.lastVisitedNodes = 0;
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
            this.blocksSwumOnOneBreath.clear();
            float blocksOnOneBreath = this.nodeEvaluator.blocksOnOneBreath();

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
                    if (this.nodeEvaluator.isSubmerged(neighbor)) {
                        float swumOnOneBreath = this.blocksSwumOnOneBreath.get(cellKey(current)) + geometricDistance;
                        if (swumOnOneBreath > blocksOnOneBreath) {
                            continue;
                        }
                        this.blocksSwumOnOneBreath.put(cellKey(neighbor), swumOnOneBreath);
                    }

                    neighbor.cameFrom = current;
                    neighbor.walkedDistance = walkedDistance;
                    neighbor.g = tentativeCost;
                    neighbor.h = this.bestHeuristic(neighbor, targets) * this.heuristicWeight;
                    if (neighbor.inOpenSet()) {
                        this.openSet.changeCost(neighbor, neighbor.g + neighbor.h);
                    } else {
                        neighbor.f = neighbor.g + neighbor.h;
                        this.openSet.insert(neighbor);
                    }
                }
            }

            this.lastVisitedNodes = visitedNodes;
            Optional<Path> result = !reachedTargets.isEmpty()
                    ? reachedTargets.stream()
                            .map(target -> this.pathEndingWhereTheCompanionCanBreathe(target.getBestNode(), targetPositions.get(target), true, blocksOnOneBreath))
                            .min(Comparator.comparingInt(Path::getNodeCount))
                    : targets.stream()
                            .map(target -> this.pathEndingWhereTheCompanionCanBreathe(target.getBestNode(), targetPositions.get(target), false, blocksOnOneBreath))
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

    private Path pathEndingWhereTheCompanionCanBreathe(Node destination, BlockPos targetPosition, boolean reachesTarget, float blocksOnOneBreath) {
        float swumToTheEnd = this.blocksSwumOnOneBreath.get(cellKey(destination));
        boolean endsSubmerged = swumToTheEnd > 0.0F && blocksOnOneBreath != CompanionSwimming.UNLIMITED_BREATH;
        boolean canSwimBack = reachesTarget && swumToTheEnd <= blocksOnOneBreath * CompanionSwimming.BREATH_SHARE_KEPT_FOR_THE_WAY_BACK;
        if (!endsSubmerged || canSwimBack) {
            return reconstructPath(destination, targetPosition, reachesTarget);
        }
        Node lastBreath = destination;
        while (lastBreath.cameFrom != null && this.blocksSwumOnOneBreath.get(cellKey(lastBreath)) > 0.0F) {
            lastBreath = lastBreath.cameFrom;
        }
        return reconstructPath(lastBreath, targetPosition, false);
    }

    private static Path reconstructPath(Node destination, BlockPos targetPosition, boolean reachesTarget) {
        List<Node> nodes = new ArrayList<>();
        Node current = destination;
        nodes.add(current);
        while (current.cameFrom != null) {
            current = current.cameFrom;
            nodes.add(0, current);
        }
        return new CompanionPath(nodes, targetPosition, reachesTarget);
    }

    private static long cellKey(Node node) {
        return BlockPos.asLong(node.x, node.y, node.z);
    }

    private static boolean isGapJump(Node first, Node second) {
        return Math.max(Math.abs(second.x - first.x), Math.abs(second.z - first.z)) >= 2;
    }
}
