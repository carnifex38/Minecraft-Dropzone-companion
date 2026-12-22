package com.dorosz.dropzone.ai.pathfinding;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionPathDebugClearPayload;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;
import com.dorosz.dropzone.network.DebugPacketDistribution;
import com.dorosz.dropzone.profiling.AiProfiler;
import com.google.common.collect.ImmutableSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.Vec3;

public class CompanionPathNavigation extends GroundPathNavigation {
    public static final int FAILED_SEARCH_MEMORY_TICKS = 30;
    private static final double FAILED_SEARCH_MEMORY_RADIUS_SQR = 2.25D;
    private static final int DEBUG_PACKET_INTERVAL_TICKS = 5;
    private static final int PROBE_REGION_MARGIN = 8;
    private static final int GROUND_SCAN_DEPTH = 64;
    private static final double SWIM_ARRIVAL_RADIUS_SQR = 0.2D * 0.2D;
    private static final double SUBMERGED_ARRIVAL_HEIGHT = 0.25D;
    private static final double SWIM_FOR_AIR_SPEED = 1.0D;
    private static final int BREATHING_SPOT_RETRY_TICKS = 10;
    private static final long TICKS_THE_GAME_WAITS_BETWEEN_RECOMPUTES = 20L;

    private final PathExecutionController executionController;
    private final StraightWalk straightWalk;
    private CompanionPathFinder companionPathFinder;
    private CompanionNodeEvaluator companionNodeEvaluator;

    private final Map<Entity, BlockPos> lastGroundedTargetPos = new WeakHashMap<>();
    private long lastDebugPacketTick = Long.MIN_VALUE;
    private boolean debugPathPublished;
    private boolean recomputingPath;
    private int minimumVisitLimit;
    @Nullable
    private BlockPos lastFailedTarget;
    @Nullable
    private BlockPos lastFailedOrigin;
    private long lastFailedTick = Long.MIN_VALUE;
    private boolean swimmingForAir;
    private boolean planningTheWayToAir;
    private long nextBreathingSpotSearchTick = Long.MIN_VALUE;

    public CompanionPathNavigation(Mob mob, Level level) {
        super(mob, level);

        JumpFailureTracker failureTracker = ((CompanionNodeEvaluator) this.nodeEvaluator).failureTracker();
        this.executionController = new PathExecutionController(mob, failureTracker);
        this.straightWalk = new StraightWalk(mob);
    }

    @Override
    public Path createPath(Entity entity, int accuracy) {
        return this.createPath(ImmutableSet.of(this.stableTargetPos(entity)), 16, true, accuracy);
    }

    @Override
    protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy, float followRange) {
        if (this.swimmingForAir && !this.planningTheWayToAir) {
            return null;
        }
        if (targets.isEmpty() || !this.canUpdatePath() || this.hasInProgressPathTo(targets)) {
            return super.createPath(targets, regionOffset, offsetUpward, accuracy, followRange);
        }
        long tick = this.level.getGameTime();
        BlockPos origin = this.mob.blockPosition();
        if (!this.recomputingPath && this.remembersFailedSearch(targets, origin, tick)) {
            long skipped = AiProfiler.start();
            if (skipped != 0L) {
                AiProfiler.record(AiProfiler.SKIPPED_PREFIX + AiProfiler.callerLabel(), skipped);
            }
            return null;
        }
        boolean degraded = !this.recomputingPath && PathSearchBudget.isExhausted(tick);
        int visitLimit = degraded
                ? PathSearchBudget.DEGRADED_NODES
                : PathSearchBudget.navigationVisitLimit(this.nearestTargetDistance(targets), this.minimumVisitLimit);
        this.setMaxVisitedNodesMultiplier(this.multiplierFor(visitLimit));
        this.companionPathFinder.setHeuristicWeight(degraded
                ? CompanionPathFinder.PROBE_HEURISTIC_WEIGHT
                : CompanionPathFinder.NAVIGATION_HEURISTIC_WEIGHT);
        this.companionPathFinder.resetLastVisitedNodes();
        long startedNanos = System.nanoTime();
        long profiled = AiProfiler.start();
        try {
            Path path = super.createPath(targets, regionOffset, offsetUpward, accuracy, followRange);
            if (!degraded) {
                this.rememberSearchOutcome(path, origin, tick);
            }
            return path;
        } finally {
            PathSearchBudget.charge(tick, System.nanoTime() - startedNanos, degraded);
            if (profiled != 0L) {
                String label = (degraded ? AiProfiler.DEGRADED_LABEL : "") + AiProfiler.callerLabel();
                AiProfiler.record(AiProfiler.PATHFIND_PREFIX + label, profiled, this.companionPathFinder.lastVisitedNodes());
            }
        }
    }

    private boolean remembersFailedSearch(Set<BlockPos> targets, BlockPos origin, long tick) {
        if (this.lastFailedTarget == null
                || tick - this.lastFailedTick >= FAILED_SEARCH_MEMORY_TICKS
                || origin.distSqr(this.lastFailedOrigin) > FAILED_SEARCH_MEMORY_RADIUS_SQR) {
            return false;
        }
        for (BlockPos target : targets) {
            if (target.distSqr(this.lastFailedTarget) <= FAILED_SEARCH_MEMORY_RADIUS_SQR) {
                return true;
            }
        }
        return false;
    }

    private void rememberSearchOutcome(@Nullable Path path, BlockPos origin, long tick) {
        if (path == null || path.canReach()) {
            this.lastFailedTarget = null;
            return;
        }
        this.lastFailedTarget = path.getTarget();
        this.lastFailedOrigin = origin;
        this.lastFailedTick = tick;
    }

    @Nullable
    public Path createProbePath(Entity target, int accuracy, float range, int maxVisitedNodes) {
        return this.createProbePath(this.stableTargetPos(target), accuracy, range, maxVisitedNodes);
    }

    @Nullable
    public Path createProbePath(BlockPos target, int accuracy, float range, int maxVisitedNodes) {
        return this.createProbePath(ImmutableSet.of(target), accuracy, range, maxVisitedNodes);
    }

    @Nullable
    public Path createProbePath(Set<BlockPos> targets, int accuracy, float range, int maxVisitedNodes) {
        if (!this.canUpdatePath()) {
            return null;
        }
        long tick = this.level.getGameTime();
        boolean degraded = maxVisitedNodes > PathSearchBudget.DEGRADED_NODES && PathSearchBudget.isExhausted(tick);
        int visitLimit = degraded ? PathSearchBudget.DEGRADED_NODES : maxVisitedNodes;
        this.companionPathFinder.setHeuristicWeight(CompanionPathFinder.PROBE_HEURISTIC_WEIGHT);
        this.companionPathFinder.resetLastVisitedNodes();
        long startedNanos = System.nanoTime();
        long profiled = AiProfiler.start();
        try {
            BlockPos origin = this.mob.blockPosition();
            int extent = (int) range + PROBE_REGION_MARGIN;
            PathNavigationRegion region = new PathNavigationRegion(
                    this.level, origin.offset(-extent, -extent, -extent), origin.offset(extent, extent, extent));
            return this.companionPathFinder.findPath(
                    region, this.mob, targets, range, accuracy, this.multiplierFor(visitLimit));
        } finally {
            PathSearchBudget.charge(tick, System.nanoTime() - startedNanos, degraded);
            if (profiled != 0L) {
                AiProfiler.record(AiProfiler.PATHFIND_PREFIX + AiProfiler.PROBE_LABEL + AiProfiler.callerLabel(),
                        profiled, this.companionPathFinder.lastVisitedNodes());
            }
        }
    }

    public boolean moveToWithMinimumSearchNodes(double x, double y, double z, double speed, int minimumNodes) {
        this.minimumVisitLimit = minimumNodes;
        try {
            return this.moveTo(x, y, z, speed);
        } finally {
            this.minimumVisitLimit = 0;
        }
    }

    @Override
    protected boolean canUpdatePath() {
        return super.canUpdatePath() || this.mob.onClimbable();
    }

    public boolean isMidGapJump() {
        return this.executionController.isMidJump();
    }

    public boolean isSwimmingForAir() {
        return this.swimmingForAir;
    }

    @Override
    public boolean moveTo(@Nullable Path path, double speed) {
        if (this.swimmingForAir && !this.planningTheWayToAir) {
            return false;
        }
        return super.moveTo(path, speed);
    }

    private void tickBreath() {
        if (this.swimmingForAir) {
            if (!this.mob.isInWater() || this.mob.getAirSupply() >= CompanionSwimming.AIR_TICKS_THAT_END_THE_BREATHER) {
                this.swimmingForAir = false;
                return;
            }
            if (this.isDone() && this.mob.isUnderWater()) {
                this.swimTowardAir();
            }
            return;
        }
        if (this.mob.isUnderWater()
                && this.mob.getAirSupply() < CompanionSwimming.AIR_TICKS_THAT_SEND_A_COMPANION_UP
                && !this.mob.canBreatheUnderwater()
                && !MobEffectUtil.hasWaterBreathing(this.mob)) {
            this.swimTowardAir();
        }
    }

    private void swimTowardAir() {
        long tick = this.level.getGameTime();
        if (tick < this.nextBreathingSpotSearchTick) {
            return;
        }
        this.nextBreathingSpotSearchTick = tick + BREATHING_SPOT_RETRY_TICKS;
        BlockPos breathingSpot = this.nearestBreathingSpot();
        if (breathingSpot == null) {
            this.swimmingForAir = false;
            return;
        }
        this.planningTheWayToAir = true;
        this.companionNodeEvaluator.setSwimsForAir(true);
        try {
            Path path = this.createPath(breathingSpot, 0);
            this.swimmingForAir = path != null && path.canReach() && this.moveTo(path, SWIM_FOR_AIR_SPEED);
        } finally {
            this.companionNodeEvaluator.setSwimsForAir(false);
            this.planningTheWayToAir = false;
        }
    }

    @Nullable
    private BlockPos nearestBreathingSpot() {
        BlockPos start = this.mob.blockPosition();
        if (!CompanionSwimming.isWater(this.level, start)) {
            return null;
        }
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        frontier.add(start);
        seen.add(start);
        while (!frontier.isEmpty() && seen.size() <= CompanionSwimming.BREATHING_SPOT_SEARCH_CELLS) {
            BlockPos cell = frontier.poll();
            if (CompanionSwimming.isBreathingSpot(this.level, cell)) {
                return cell;
            }
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = cell.relative(direction);
                if (seen.add(neighbor) && CompanionSwimming.isSwimmable(this.level, neighbor)) {
                    frontier.add(neighbor);
                }
            }
        }
        return null;
    }

    public boolean isDivingAlongItsPath() {
        if (this.path == null || this.path.isDone() || !this.mob.isInWater()) {
            return false;
        }
        return CompanionSwimming.isSubmergedCell(this.level, this.path.getNextNodePos());
    }

    @Override
    protected void followThePath() {
        Node next = this.path.getNextNode();
        if (!this.mob.isInWater() || !CompanionSwimming.isWater(this.level, next.asBlockPos())) {
            if (!this.executionController.isMidJump()
                    && this.straightWalk.aimAlong(this.path) == StraightWalk.Outcome.ROUTE_IS_LOST) {
                this.planAFreshRoute();
                if (this.isDone()) {
                    return;
                }
            }
            Path followed = this.path;
            super.followThePath();
            if (this.path == null) {
                this.rememberAJumpItNeverStarted(followed);
            }
            return;
        }
        Vec3 spot = this.mob.position();
        double xDif = next.x + 0.5D - spot.x;
        double zDif = next.z + 0.5D - spot.z;
        double yDif = Math.abs(next.y - spot.y);
        boolean atTheRightDepth = CompanionSwimming.isSubmergedCell(this.level, next.asBlockPos())
                ? yDif <= SUBMERGED_ARRIVAL_HEIGHT
                : yDif < 1.0D;
        if (atTheRightDepth && xDif * xDif + zDif * zDif <= SWIM_ARRIVAL_RADIUS_SQR) {
            this.path.advance();
        }
        this.doStuckDetection(spot);
    }

    private void rememberAJumpItNeverStarted(Path abandoned) {
        int next = abandoned.getNextNodeIndex();
        if (next <= 0 || next >= abandoned.getNodeCount()) {
            return;
        }
        Node from = abandoned.getNode(next - 1);
        Node to = abandoned.getNode(next);
        if (PathExecutionController.isJumpBetween(from, to)) {
            this.companionNodeEvaluator.failureTracker().recordFailure(from.asBlockPos(), to.asBlockPos());
        }
    }

    private void planAFreshRoute() {
        this.timeLastRecompute = this.level.getGameTime() - TICKS_THE_GAME_WAITS_BETWEEN_RECOMPUTES - 1L;
        this.recomputePath();
    }

    @Override
    public boolean shouldRecomputePath(BlockPos changed) {
        if (changed.closerToCenterThan(this.mob.position(), StraightWalk.FARTHEST_GROUND_IT_JUDGES)) {
            this.straightWalk.groundChanged();
        }
        Path route = this.path;
        if (route == null || !this.straightWalk.isWalkingALane(route)) {
            return super.shouldRecomputePath(changed);
        }
        int aimedAt = route.getNextNodeIndex();
        route.setNextNodeIndex(this.straightWalk.indexTheLaneBeganAt());
        try {
            return super.shouldRecomputePath(changed);
        } finally {
            route.setNextNodeIndex(aimedAt);
        }
    }

    public boolean isWalkingALane() {
        return this.path != null && !this.path.isDone() && this.straightWalk.isWalkingALane(this.path);
    }

    public boolean canSearchNow() {
        return this.canUpdatePath();
    }

    public int lastVisitedNodes() {
        return this.companionPathFinder.lastVisitedNodes();
    }

    @Override
    public void recomputePath() {
        this.recomputingPath = true;
        try {
            super.recomputePath();
        } finally {
            this.recomputingPath = false;
        }
    }

    private float multiplierFor(int visitLimit) {
        return visitLimit / (float) this.companionPathFinder.maxVisitedNodes();
    }

    private boolean hasInProgressPathTo(Set<BlockPos> targets) {
        return this.path != null && !this.path.isDone() && targets.contains(this.getTargetPos());
    }

    private double nearestTargetDistance(Set<BlockPos> targets) {
        BlockPos origin = this.mob.blockPosition();
        double nearestSqr = Double.MAX_VALUE;
        for (BlockPos target : targets) {
            nearestSqr = Math.min(nearestSqr, origin.distSqr(target));
        }
        return Math.sqrt(nearestSqr);
    }

    private BlockPos stableTargetPos(Entity entity) {
        BlockPos current = entity.blockPosition();
        if (entity.onGround()) {
            this.lastGroundedTargetPos.put(entity, current);
            return current;
        }
        if (isFlying(entity)) {
            return this.groundBeneath(entity);
        }
        BlockPos remembered = this.lastGroundedTargetPos.get(entity);
        if (remembered == null) {
            return current;
        }
        return new BlockPos(current.getX(), remembered.getY(), current.getZ());
    }

    private static boolean isFlying(Entity entity) {
        return entity instanceof Player player && player.getAbilities().flying
                || entity instanceof LivingEntity living && living.isFallFlying();
    }

    private BlockPos groundBeneath(Entity entity) {
        BlockPos.MutableBlockPos pos = entity.blockPosition().mutable();
        int lowest = Math.max(this.level.getMinBuildHeight(), pos.getY() - GROUND_SCAN_DEPTH);
        while (pos.getY() > lowest) {
            pos.move(0, -1, 0);
            if (!this.level.getBlockState(pos).getCollisionShape(this.level, pos).isEmpty()) {
                return pos.above();
            }
        }
        return entity.blockPosition();
    }

    public int lastUncachedPathTypeLookups() {
        return this.companionNodeEvaluator.uncachedPathTypeLookups();
    }

    public int lastArcCollisionChecks() {
        return this.companionNodeEvaluator.arcCollisionChecks();
    }

    public boolean canPathNow() {
        return this.canUpdatePath();
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.companionNodeEvaluator = new CompanionNodeEvaluator();
        this.nodeEvaluator = this.companionNodeEvaluator;
        this.nodeEvaluator.setCanPassDoors(true);
        this.nodeEvaluator.setCanOpenDoors(true);
        this.companionPathFinder = new CompanionPathFinder(this.companionNodeEvaluator, maxVisitedNodes);
        return this.companionPathFinder;
    }

    @Override
    public void stop() {
        if (DebugSettings.hasPathDebugViewers() && this.isInProgress()) {
            Dropzone.LOGGER.info("[dropzone-follow] {} navigation.stop() called (was in progress) at {}",
                    this.mob.getUUID(), new Throwable().getStackTrace()[1]);
        }
        super.stop();
    }

    @Override
    public void tick() {
        this.tickBreath();
        super.tick();

        boolean wantsSprint = this.mob instanceof CompanionEntity companion && companion.wantsSprintToMatchOwner();
        Path path = this.getPath();
        boolean jumpFailed = this.executionController.tick(path, wantsSprint);
        if (jumpFailed) {
            if (DebugSettings.hasPathDebugViewers()) {
                Dropzone.LOGGER.info("[dropzone-follow] {} navigation stopped by a failed jump", this.mob.getUUID());
            }
            this.stop();
            if (this.mob.getMoveControl() instanceof CompanionMoveControl moveControl) {
                moveControl.cancelMovement();
            }
        }

        if (!(this.level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!DebugSettings.hasPathDebugViewers()) {
            this.debugPathPublished = false;
            return;
        }
        long tick = serverLevel.getGameTime();
        if (this.lastDebugPacketTick != Long.MIN_VALUE
                && tick - this.lastDebugPacketTick < DEBUG_PACKET_INTERVAL_TICKS) {
            return;
        }
        this.lastDebugPacketTick = tick;

        if (path != null) {
            this.debugPathPublished = DebugPacketDistribution.sendToAuthorizedTrackingPlayers(
                    serverLevel,
                    this.mob,
                    DebugSettings::isPathDebugEnabled,
                    CompanionPathDebugPayload.of(this.mob.getId(), path, this.getMaxDistanceToWaypoint())
            );
        } else if (this.debugPathPublished) {
            DebugPacketDistribution.sendToAuthorizedTrackingPlayers(
                    serverLevel,
                    this.mob,
                    DebugSettings::isPathDebugEnabled,
                    new CompanionPathDebugClearPayload(this.mob.getId())
            );
            this.debugPathPublished = false;
        }
    }
}
