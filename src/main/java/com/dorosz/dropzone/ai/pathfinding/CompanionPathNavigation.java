package com.dorosz.dropzone.ai.pathfinding;

import java.util.Map;
import java.util.WeakHashMap;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionPathDebugClearPayload;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;
import com.dorosz.dropzone.network.DebugPacketDistribution;
import com.google.common.collect.ImmutableSet;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;

public class CompanionPathNavigation extends GroundPathNavigation {
    private static final int DEBUG_PACKET_INTERVAL_TICKS = 5;

    private final PathExecutionController executionController;

    private final Map<Entity, BlockPos> lastGroundedTargetPos = new WeakHashMap<>();
    private long lastDebugPacketTick = Long.MIN_VALUE;
    private boolean debugPathPublished;

    public CompanionPathNavigation(Mob mob, Level level) {
        super(mob, level);

        JumpFailureTracker failureTracker = ((CompanionNodeEvaluator) this.nodeEvaluator).failureTracker();
        this.executionController = new PathExecutionController(mob, failureTracker);

        this.setMaxVisitedNodesMultiplier(3.0F);
    }

    @Override
    public Path createPath(Entity entity, int accuracy) {
        return this.createPath(ImmutableSet.of(this.stableTargetPos(entity)), 16, true, accuracy);
    }

    private BlockPos stableTargetPos(Entity entity) {
        BlockPos current = entity.blockPosition();
        if (entity.onGround()) {
            this.lastGroundedTargetPos.put(entity, current);
            return current;
        }
        BlockPos remembered = this.lastGroundedTargetPos.get(entity);
        if (remembered == null) {
            return current;
        }
        return new BlockPos(current.getX(), remembered.getY(), current.getZ());
    }

    public boolean canPathNow() {
        return this.canUpdatePath();
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new CompanionNodeEvaluator();
        this.nodeEvaluator.setCanPassDoors(true);
        this.nodeEvaluator.setCanOpenDoors(true);
        return new CompanionPathFinder((CompanionNodeEvaluator) this.nodeEvaluator, maxVisitedNodes);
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
        super.tick();

        boolean wantsSprint = this.mob instanceof CompanionEntity companion && companion.wantsSprintToMatchOwner();
        Path path = this.getPath();
        boolean jumpFailed = this.executionController.tick(path, wantsSprint);
        if (jumpFailed) {
            if (DebugSettings.hasPathDebugViewers()) {
                Dropzone.LOGGER.info("[dropzone-follow] {} navigation stopped by a failed jump", this.mob.getUUID());
            }
            this.stop();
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
