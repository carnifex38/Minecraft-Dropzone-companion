package com.dorosz.dropzone.ai.pathfinding;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

public class CompanionMoveControl extends MoveControl {
    private static final double CLIMB_NODE_PASSED_HEIGHT = 0.6D;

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
        if (!this.mob.horizontalCollision && isClimbingUpTowardNextPathNode()) {
            this.mob.getJumpControl().jump();
        }
    }

    private boolean isClimbingUpTowardNextPathNode() {
        Path path = this.mob.getNavigation().getPath();
        if (path == null || path.isDone() || path.getNextNodeIndex() == 0) {
            return false;
        }
        Node previous = path.getNode(path.getNextNodeIndex() - 1);
        Node next = path.getNextNode();
        return previous.x == next.x && previous.z == next.z && next.y > previous.y
                && this.mob.getY() < next.y + CLIMB_NODE_PASSED_HEIGHT;
    }
}
