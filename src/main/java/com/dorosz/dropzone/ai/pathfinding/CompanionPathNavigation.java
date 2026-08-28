package com.dorosz.dropzone.ai.pathfinding;

import java.util.Map;
import java.util.WeakHashMap;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;
import com.google.common.collect.ImmutableSet;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;

public class CompanionPathNavigation extends GroundPathNavigation {
    private final PathExecutionController executionController;

    private final Map<Entity, BlockPos> lastGroundedTargetPos = new WeakHashMap<>();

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
        return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
    }

    @Override
    public void tick() {
        super.tick();

        Path path = this.getPath();
        boolean jumpFailed = this.executionController.tick(path);
        if (jumpFailed) {

            this.stop();
        }

        if (DebugSettings.isPathDebugEnabled() && FMLEnvironment.dist.isClient() && path != null) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    this.mob,
                    CompanionPathDebugPayload.of(this.mob.getId(), path, this.getMaxDistanceToWaypoint())
            );
        }
    }
}
