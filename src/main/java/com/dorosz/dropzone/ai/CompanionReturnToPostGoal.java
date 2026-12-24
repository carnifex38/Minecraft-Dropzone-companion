package com.dorosz.dropzone.ai;

import java.util.EnumSet;
import java.util.Optional;

import com.dorosz.dropzone.ai.hazard.DangerZones;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class CompanionReturnToPostGoal extends Goal {
    private static final double RETURN_SPEED = 1.0D;
    private static final int REPATH_INTERVAL_TICKS = 20;
    private static final int TELEPORT_AFTER_STALLED_TICKS = 100;
    private static final double PROGRESS_PER_INTERVAL = 0.5D;
    private static final double LAST_STEPS_WALKED_STRAIGHT = 2.0D;

    private final CompanionEntity companion;
    private int ticksSinceRepath;
    private BlockPos pathedToPost;
    private int stalledTicks;
    private double lastDistanceToPost;

    public CompanionReturnToPostGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.companion.wantsToReturnToPost();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.wantsToReturnToPost();
    }

    @Override
    public void start() {
        this.ticksSinceRepath = 0;
        this.stalledTicks = 0;
        this.lastDistanceToPost = this.distanceToPost();
        this.companion.debugCombatLog("returnToPost: heading back to {} from {} blocks away",
                this.companion.getStayPost().orElse(null), String.format("%.1f", this.lastDistanceToPost));
        this.pathToPost();
    }

    @Override
    public void tick() {
        if (!this.companion.getStayPost().equals(Optional.ofNullable(this.pathedToPost))) {
            this.stalledTicks = 0;
            this.lastDistanceToPost = this.distanceToPost();
            this.ticksSinceRepath = 0;
            this.pathToPost();
            return;
        }
        if (this.companion.getNavigation().isDone() && this.distanceToPost() <= LAST_STEPS_WALKED_STRAIGHT) {
            Vec3 center = this.companion.stayPostCenter();
            this.companion.getMoveControl().setWantedPosition(center.x, center.y, center.z, RETURN_SPEED);
        }
        if (++this.ticksSinceRepath < REPATH_INTERVAL_TICKS) {
            return;
        }
        this.ticksSinceRepath = 0;
        double distance = this.distanceToPost();
        this.stalledTicks = distance <= this.lastDistanceToPost - PROGRESS_PER_INTERVAL ? 0 : this.stalledTicks + REPATH_INTERVAL_TICKS;
        this.lastDistanceToPost = distance;
        if (this.stalledTicks >= TELEPORT_AFTER_STALLED_TICKS) {
            this.stalledTicks = 0;
            if (this.canStandAtPost() && !DangerZones.reachesStandingSpot(this.companion.level(), this.companion.stayPostCenter())) {
                Vec3 center = this.companion.stayPostCenter();
                this.companion.debugCombatLog("returnToPost: no progress for {} ticks, teleporting back to the post", TELEPORT_AFTER_STALLED_TICKS);
                this.companion.getNavigation().stop();
                this.companion.moveTo(center.x, center.y, center.z, this.companion.getYRot(), this.companion.getXRot());
                return;
            }
        }
        if (this.companion.getNavigation().isDone()) {
            this.pathToPost();
        }
    }

    @Override
    public void stop() {
        this.companion.getNavigation().stop();
        this.companion.debugCombatLog("returnToPost: stopped {} blocks from the post (atPost={}, engageableTarget={})",
                String.format("%.1f", this.distanceToPost()), this.companion.isAtStayPost(), this.companion.hasEngageableTarget());
    }

    private void pathToPost() {
        this.pathedToPost = this.companion.getStayPost().orElse(null);
        Vec3 center = this.companion.stayPostCenter();
        this.companion.getNavigation().moveTo(center.x, center.y, center.z, RETURN_SPEED);
    }

    private double distanceToPost() {
        return Math.sqrt(this.companion.position().distanceToSqr(this.companion.stayPostCenter()));
    }

    private boolean canStandAtPost() {
        BlockPos post = this.companion.getStayPost().orElse(null);
        if (post == null) {
            return false;
        }
        Level level = this.companion.level();
        return level.noCollision(this.companion, this.companion.getDimensions(this.companion.getPose()).makeBoundingBox(this.companion.stayPostCenter()))
                && !level.getBlockState(post.below()).getCollisionShape(level, post.below()).isEmpty();
    }
}
