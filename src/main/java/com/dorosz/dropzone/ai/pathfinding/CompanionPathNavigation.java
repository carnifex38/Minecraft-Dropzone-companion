package com.dorosz.dropzone.ai.pathfinding;

import java.util.Map;
import java.util.WeakHashMap;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.network.CompanionPathDebugClearPayload;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;
import com.google.common.collect.ImmutableSet;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.neoforged.neoforge.network.PacketDistributor;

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
        if (entity.onGround()) {
            BlockPos pos = entity.blockPosition();
            this.lastGroundedTargetPos.put(entity, pos);
            return pos;
        }
        BlockPos remembered = this.lastGroundedTargetPos.get(entity);
        return remembered != null ? remembered : entity.blockPosition();
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new CompanionNodeEvaluator();
        this.nodeEvaluator.setCanPassDoors(true);
        this.nodeEvaluator.setCanOpenDoors(true);
        return new CompanionPathFinder((CompanionNodeEvaluator) this.nodeEvaluator, maxVisitedNodes);
    }

    @Override
    public void tick() {
        super.tick();

        Path path = this.getPath();
        boolean jumpFailed = this.executionController.tick(path);
        if (jumpFailed) {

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
            this.debugPathPublished = this.sendToAuthorizedTrackingPlayers(
                    serverLevel,
                    CompanionPathDebugPayload.of(this.mob.getId(), path, this.getMaxDistanceToWaypoint())
            );
        } else if (this.debugPathPublished) {
            this.sendToAuthorizedTrackingPlayers(
                    serverLevel,
                    new CompanionPathDebugClearPayload(this.mob.getId())
            );
            this.debugPathPublished = false;
        }
    }

    private boolean sendToAuthorizedTrackingPlayers(
            ServerLevel serverLevel,
            net.minecraft.network.protocol.common.custom.CustomPacketPayload payload
    ) {
        boolean sent = false;
        double trackingRange = this.mob.getType().clientTrackingRange() * 16.0D;
        double trackingRangeSqr = trackingRange * trackingRange;
        for (ServerPlayer player : serverLevel.getChunkSource().chunkMap.getPlayers(this.mob.chunkPosition(), false)) {
            if (DebugSettings.isPathDebugEnabled(player.getUUID())
                    && player.createCommandSourceStack().hasPermission(2)
                    && player.distanceToSqr(this.mob) <= trackingRangeSqr) {
                PacketDistributor.sendToPlayer(player, payload);
                sent = true;
            }
        }
        return sent;
    }
}
