package com.dorosz.dropzone.ai.pathfinding;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class CompanionMoveControl extends MoveControl {
    private static final double CLIMB_RISE_EPSILON = 0.001D;
    private static final double CLIMB_LET_GO_HEIGHT = 0.3D;
    private static final double CLIMB_SINK_SPEED = 0.15D;
    private static final double FOOTING_PRESS_SPEED = 0.08D;
    private static final double SWIM_TURN_EPSILON_SQR = 1.0E-4D;
    private static final double SLOWEST_SWIM_PACE = 0.5D;
    private static final double FASTEST_SWIM_PACE = 1.5D;

    private boolean strafeLookAheadChecked;

    public CompanionMoveControl(Mob mob) {
        super(mob);
    }

    public void strafeAtSpeed(float forward, float strafe, double speedModifier) {
        this.operation = Operation.STRAFE;
        this.strafeForwards = forward;
        this.strafeRight = strafe;
        this.speedModifier = speedModifier;
        this.strafeLookAheadChecked = true;
    }

    public void cancelMovement() {
        this.operation = Operation.WAIT;
        this.mob.setZza(0.0F);
        this.mob.setXxa(0.0F);
    }

    @Override
    public void strafe(float forward, float strafe) {
        super.strafe(forward, strafe);
        this.strafeLookAheadChecked = false;
    }

    @Override
    public void tick() {
        if (this.operation == Operation.STRAFE && this.strafeLookAheadChecked) {
            tickCheckedStrafe();
            return;
        }
        if (this.operation == Operation.MOVE_TO) {
            if (this.mob.onClimbable()) {
                tickClimbing();
                return;
            }
            if (this.mob.isInWater()) {
                tickSwimming();
                return;
            }
            if (isAtFenceGate()) {
                tickPastFenceGate();
                return;
            }
        }
        super.tick();
    }

    private void tickCheckedStrafe() {
        this.strafeLookAheadChecked = false;
        this.operation = Operation.WAIT;
        this.mob.setSpeed((float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
        this.mob.setZza(this.strafeForwards);
        this.mob.setXxa(this.strafeRight);
    }

    private boolean isAtFenceGate() {
        BlockPos pos = this.mob.blockPosition();
        return this.mob.level().getBlockState(pos).getBlock() instanceof FenceGateBlock;
    }

    private void tickPastFenceGate() {
        this.operation = Operation.WAIT;
        double xDif = this.wantedX - this.mob.getX();
        double zDif = this.wantedZ - this.mob.getZ();
        double yDif = this.wantedY - this.mob.getY();
        double distSqr = xDif * xDif + yDif * yDif + zDif * zDif;
        if (distSqr < (double) MoveControl.MIN_SPEED_SQR) {
            this.mob.setZza(0.0F);
            return;
        }

        float yaw = (float) (Mth.atan2(zDif, xDif) * 180.0F / (float) Math.PI) - 90.0F;
        this.mob.setYRot(this.rotlerp(this.mob.getYRot(), yaw, 90.0F));
        this.mob.setSpeed((float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
        if (yDif > (double) this.mob.maxUpStep() && xDif * xDif + zDif * zDif < (double) Math.max(1.0F, this.mob.getBbWidth())) {
            this.mob.getJumpControl().jump();
            this.operation = Operation.JUMPING;
        }
    }

    private void tickClimbing() {
        this.operation = Operation.WAIT;
        if (this.isMidGapJump()) {
            this.steerTowardWantedPosition();
            return;
        }
        Node next = this.nextPathNode();
        double rise = (next == null ? this.wantedY : next.y) - this.mob.getY();
        boolean airborne = !this.mob.onGround();
        boolean climbingUp = rise > CLIMB_RISE_EPSILON;
        if (airborne && rise < -CLIMB_LET_GO_HEIGHT) {
            this.sinkInPlace();
            return;
        }
        if (!this.steerTowardWantedPosition()) {
            return;
        }
        if (!climbingUp) {
            this.settleAtNodeHeight(rise);
            return;
        }
        boolean sameColumn = next != null && next.x == this.mob.getBlockX() && next.z == this.mob.getBlockZ();
        if (!this.mob.horizontalCollision && (airborne || sameColumn)) {
            this.mob.getJumpControl().jump();
        }
    }

    private void tickSwimming() {
        this.operation = Operation.WAIT;
        Node next = this.nextPathNode();
        double xDif = this.wantedX - this.mob.getX();
        double zDif = this.wantedZ - this.mob.getZ();
        double yDif = (next == null ? this.wantedY : next.y) - this.mob.getY();
        double horizontalSqr = xDif * xDif + zDif * zDif;
        if (horizontalSqr + yDif * yDif < (double) MoveControl.MIN_SPEED_SQR) {
            this.mob.setZza(0.0F);
            return;
        }
        if (horizontalSqr > SWIM_TURN_EPSILON_SQR) {
            float yaw = (float) (Mth.atan2(zDif, xDif) * 180.0F / (float) Math.PI) - 90.0F;
            this.mob.setYRot(this.rotlerp(this.mob.getYRot(), yaw, 90.0F));
        }
        this.mob.setSpeed((float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
        this.mob.setZza(0.0F);
        if (next != null && CompanionSwimming.isSubmergedCell(this.mob.level(), next.asBlockPos())) {
            this.mob.setDeltaMovement(CompanionSwimming.strokeToward(xDif, yDif, zDif, CompanionSwimming.SUBMERGED_BLOCKS_PER_TICK));
            return;
        }
        double pace = CompanionSwimming.SURFACE_BLOCKS_PER_TICK * Mth.clamp(this.speedModifier, SLOWEST_SWIM_PACE, FASTEST_SWIM_PACE);
        Vec3 stroke = CompanionSwimming.strokeToward(xDif, 0.0D, zDif, pace);
        this.mob.setDeltaMovement(stroke.x, this.mob.getDeltaMovement().y, stroke.z);
        boolean ontoLand = next != null && !CompanionSwimming.isWater(this.mob.level(), next.asBlockPos());
        if (ontoLand && yDif > (double) this.mob.maxUpStep() && horizontalSqr < (double) Math.max(1.0F, this.mob.getBbWidth())) {
            this.mob.getJumpControl().jump();
        }
    }

    private boolean isMidGapJump() {
        return this.mob.getNavigation() instanceof CompanionPathNavigation navigation && navigation.isMidGapJump();
    }

    private boolean steerTowardWantedPosition() {
        double xDif = this.wantedX - this.mob.getX();
        double zDif = this.wantedZ - this.mob.getZ();
        double yDif = this.wantedY - this.mob.getY();
        double distSqr = xDif * xDif + yDif * yDif + zDif * zDif;
        if (distSqr < (double) MoveControl.MIN_SPEED_SQR) {
            this.mob.setZza(0.0F);
            return false;
        }

        float yaw = (float) (Mth.atan2(zDif, xDif) * 180.0F / (float) Math.PI) - 90.0F;
        this.mob.setYRot(this.rotlerp(this.mob.getYRot(), yaw, 90.0F));
        this.mob.setSpeed((float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
        return true;
    }

    @Nullable
    private Node nextPathNode() {
        Path path = this.mob.getNavigation().getPath();
        return path == null || path.isDone() ? null : path.getNextNode();
    }

    private void sinkInPlace() {
        this.mob.setZza(0.0F);
        this.mob.setXxa(0.0F);
        this.mob.setDeltaMovement(0.0D, Math.min(this.mob.getDeltaMovement().y, 0.0D), 0.0D);
    }

    private void settleAtNodeHeight(double rise) {
        Vec3 motion = this.mob.getDeltaMovement();
        double vertical = this.hasFootingJustBelow() ? Math.min(motion.y, -FOOTING_PRESS_SPEED) : Mth.clamp(rise, -CLIMB_SINK_SPEED, 0.0D);
        if (vertical != motion.y) {
            this.mob.setDeltaMovement(motion.x, vertical, motion.z);
        }
    }

    private boolean hasFootingJustBelow() {
        return this.mob.onGround()
                || !this.mob.level().noCollision(this.mob, this.mob.getBoundingBox().move(0.0D, -FOOTING_PRESS_SPEED, 0.0D));
    }
}
