package com.dorosz.dropzone.ai.pathfinding;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;

public class CompanionMoveControl extends MoveControl {
    private static final double CLIMB_RISE_EPSILON = 0.001D;
    private static final double CLIMB_LET_GO_HEIGHT = 0.3D;
    private static final double CLIMB_SINK_SPEED = 0.15D;
    private static final double CLIMB_RISE_SPEED = 0.1176D;
    private static final double FOOTING_PRESS_SPEED = 0.08D;
    private static final double SWIM_TURN_EPSILON_SQR = 1.0E-4D;
    private static final double HAND_OVER_HAND_SPEED = 0.1D;
    private static final double HAND_OVER_HAND_RISE_SPEED = 0.12D;
    private static final double HAND_OVER_HAND_HEIGHT_SLACK = 0.02D;
    private static final double HANG_HEIGHT_ABOVE_THE_CELL_FLOOR = 0.03D;
    private static final double LEAP_TAKEOFF_DISTANCE_FROM_THE_EDGE = 0.25D;
    private static final double LEAP_TAKEOFF_SLACK = 0.05D;
    private static final double LEAP_WALK_SPEED = 0.1D;
    private static final double LEAP_REACH_SPEED = 0.15D;
    private static final double LEAP_MARGIN_PAST_THE_EDGE = 0.05D;
    private static final double LEAP_SIDEWAYS_SLACK = 0.1D;
    private static final double GRAVITY = 0.08D;
    private static final double VERTICAL_DRAG = 0.98D;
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
            if (tickLeapOntoClimbable()) {
                return;
            }
            if (isAtFenceGate()) {
                tickPastFenceGate();
                return;
            }
        } else {
            holdOnAboveADangerousDrop();
        }
        super.tick();
    }

    private void holdOnAboveADangerousDrop() {
        if (this.mob.onGround() || !this.mob.onClimbable() || !this.hangsOverADangerousDrop()) {
            return;
        }
        Vec3 motion = this.mob.getDeltaMovement();
        double hold = Mth.clamp(this.heightDifferenceToItsHangingSpot(), -CLIMB_SINK_SPEED, HAND_OVER_HAND_RISE_SPEED);
        this.mob.setDeltaMovement(0.0D, Math.max(motion.y, hold), 0.0D);
    }

    private double heightDifferenceToItsHangingSpot() {
        return this.mob.getBlockY() + HANG_HEIGHT_ABOVE_THE_CELL_FLOOR - this.mob.getY();
    }

    private boolean hangsOverADangerousDrop() {
        BlockPos.MutableBlockPos cell = this.mob.blockPosition().mutable();
        for (int drop = 1; drop <= this.mob.getMaxFallDistance(); drop++) {
            cell.move(Direction.DOWN);
            BlockState state = this.mob.level().getBlockState(cell);
            if (state.is(BlockTags.CLIMBABLE)) {
                return false;
            }
            if (drop == 1 && !state.getCollisionShape(this.mob.level(), cell).isEmpty()) {
                return false;
            }
            PathType landing = WalkNodeEvaluator.getPathTypeStatic(this.mob, cell);
            if (landing != PathType.OPEN) {
                return this.mob.getPathfindingMalus(landing) < 0.0F
                        || landing == PathType.DAMAGE_FIRE
                        || landing == PathType.DAMAGE_CAUTIOUS;
            }
        }
        return true;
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
        boolean footing = this.hasFootingJustBelow();
        boolean airborne = !this.mob.onGround() || !footing;
        boolean climbingUp = rise > CLIMB_RISE_EPSILON;
        if (airborne && rise < -CLIMB_LET_GO_HEIGHT) {
            if (this.hangsOverADangerousDrop()) {
                this.moveHandOverHand(this.heightDifferenceToItsHangingSpot(), next != null);
            } else {
                this.sinkInPlace();
            }
            return;
        }
        if (!footing && next != null && this.hangsOnTheWayTo(next, climbingUp)) {
            this.moveHandOverHand(rise + HANG_HEIGHT_ABOVE_THE_CELL_FLOOR, true);
            return;
        }
        if (!this.steerTowardWantedPosition()) {
            this.holdOnAboveADangerousDrop();
            return;
        }
        if (!climbingUp) {
            this.settleAtNodeHeight(rise, footing);
            return;
        }
        if (airborne) {
            this.keepRising();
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

    private boolean hangsOnTheWayTo(Node next, boolean climbingUp) {
        if (!this.mob.level().getBlockState(next.asBlockPos()).is(BlockTags.CLIMBABLE)) {
            return false;
        }
        boolean anotherColumn = next.x != this.mob.getBlockX() || next.z != this.mob.getBlockZ();
        return anotherColumn || !climbingUp;
    }

    private void moveHandOverHand(double heightDifference, boolean sideways) {
        double xDif = this.wantedX - this.mob.getX();
        double zDif = this.wantedZ - this.mob.getZ();
        double horizontal = Math.sqrt(xDif * xDif + zDif * zDif);
        if (sideways && horizontal * horizontal > SWIM_TURN_EPSILON_SQR) {
            float yaw = (float) (Mth.atan2(zDif, xDif) * 180.0F / (float) Math.PI) - 90.0F;
            this.mob.setYRot(this.rotlerp(this.mob.getYRot(), yaw, 90.0F));
        }
        this.mob.setSpeed((float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
        this.mob.setZza(0.0F);
        this.mob.setXxa(0.0F);
        double vertical = Mth.clamp(heightDifference, -CLIMB_SINK_SPEED, HAND_OVER_HAND_RISE_SPEED);
        boolean atItsHeight = Math.abs(heightDifference) <= HAND_OVER_HAND_HEIGHT_SLACK;
        double along = sideways && atItsHeight ? Math.min(horizontal, HAND_OVER_HAND_SPEED) : 0.0D;
        double scale = horizontal > 1.0E-6D ? along / horizontal : 0.0D;
        this.mob.setDeltaMovement(xDif * scale, vertical, zDif * scale);
    }

    private boolean tickLeapOntoClimbable() {
        Path path = this.mob.getNavigation().getPath();
        if (path == null || path.isDone()) {
            return false;
        }
        Node next = path.getNextNode();
        Node from = path.getPreviousNode();
        if (from == null || !this.isLeapOntoAClimbable(from, next)) {
            return false;
        }
        int stepX = next.x - from.x;
        int stepZ = next.z - from.z;
        double takeoffX = from.x + 0.5D + stepX * LEAP_TAKEOFF_DISTANCE_FROM_THE_EDGE;
        double takeoffZ = from.z + 0.5D + stepZ * LEAP_TAKEOFF_DISTANCE_FROM_THE_EDGE;
        this.operation = Operation.WAIT;
        float yaw = (float) (Mth.atan2(stepZ, stepX) * 180.0F / (float) Math.PI) - 90.0F;
        this.mob.setYRot(this.rotlerp(this.mob.getYRot(), yaw, 90.0F));
        this.mob.setSpeed((float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
        this.mob.setZza(0.0F);
        this.mob.setXxa(0.0F);
        this.mob.setSprinting(false);
        Vec3 motion = this.mob.getDeltaMovement();
        if (this.mob.onGround()) {
            double xDif = takeoffX - this.mob.getX();
            double zDif = takeoffZ - this.mob.getZ();
            double distance = Math.sqrt(xDif * xDif + zDif * zDif);
            if (distance > LEAP_TAKEOFF_SLACK) {
                double scale = Math.min(distance, LEAP_WALK_SPEED) / distance;
                this.mob.setDeltaMovement(xDif * scale, motion.y, zDif * scale);
                return true;
            }
            this.mob.setDeltaMovement(0.0D, motion.y, 0.0D);
            this.mob.getJumpControl().jump();
            return true;
        }
        double sidewaysOffset = stepX != 0 ? this.mob.getZ() - takeoffZ : this.mob.getX() - takeoffX;
        double toTheEdge = stepX != 0
                ? (stepX > 0 ? next.x - this.mob.getX() : this.mob.getX() - (next.x + 1.0D))
                : (stepZ > 0 ? next.z - this.mob.getZ() : this.mob.getZ() - (next.z + 1.0D));
        double reach = toTheEdge + LEAP_MARGIN_PAST_THE_EDGE;
        boolean lined = Math.abs(sidewaysOffset) <= LEAP_SIDEWAYS_SLACK && toTheEdge >= 0.0D && toTheEdge <= 1.0D;
        double hangHeight = next.y + HANG_HEIGHT_ABOVE_THE_CELL_FLOOR;
        if (lined && this.staysAbove(hangHeight, motion.y, Mth.ceil(reach / LEAP_REACH_SPEED))) {
            double stride = Math.min(reach, LEAP_REACH_SPEED);
            this.mob.setDeltaMovement(stepX * stride, motion.y, stepZ * stride);
        } else {
            this.mob.setDeltaMovement(0.0D, motion.y, 0.0D);
        }
        return true;
    }

    private boolean isLeapOntoAClimbable(Node from, Node next) {
        if (next.y != from.y + 1 || Math.abs(next.x - from.x) + Math.abs(next.z - from.z) != 1) {
            return false;
        }
        BlockPos below = next.asBlockPos().below();
        BlockState stateBelow = this.mob.level().getBlockState(below);
        return this.mob.level().getBlockState(next.asBlockPos()).is(BlockTags.CLIMBABLE)
                && !stateBelow.is(BlockTags.CLIMBABLE)
                && stateBelow.getCollisionShape(this.mob.level(), below).isEmpty();
    }

    private boolean staysAbove(double height, double verticalSpeed, int ticks) {
        double feet = this.mob.getY();
        double speed = verticalSpeed;
        if (feet < height) {
            return false;
        }
        for (int tick = 0; tick < ticks; tick++) {
            feet += speed;
            speed = (speed - GRAVITY) * VERTICAL_DRAG;
            if (feet < height) {
                return false;
            }
        }
        return true;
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

    private void keepRising() {
        Vec3 motion = this.mob.getDeltaMovement();
        if (motion.y < CLIMB_RISE_SPEED) {
            this.mob.setDeltaMovement(motion.x, CLIMB_RISE_SPEED, motion.z);
        }
    }

    private void sinkInPlace() {
        this.mob.setZza(0.0F);
        this.mob.setXxa(0.0F);
        this.mob.setDeltaMovement(0.0D, Math.min(this.mob.getDeltaMovement().y, 0.0D), 0.0D);
    }

    private void settleAtNodeHeight(double rise, boolean footing) {
        Vec3 motion = this.mob.getDeltaMovement();
        double vertical;
        if (footing) {
            vertical = Math.min(motion.y, -FOOTING_PRESS_SPEED);
        } else if (this.hangsOverADangerousDrop()) {
            vertical = Mth.clamp(Math.max(rise, this.heightDifferenceToItsHangingSpot()), -CLIMB_SINK_SPEED, 0.0D);
        } else {
            vertical = Mth.clamp(rise, -CLIMB_SINK_SPEED, 0.0D);
        }
        if (vertical != motion.y) {
            this.mob.setDeltaMovement(motion.x, vertical, motion.z);
        }
    }

    private boolean hasFootingJustBelow() {
        return !this.mob.level().noCollision(this.mob, this.mob.getBoundingBox().move(0.0D, -FOOTING_PRESS_SPEED, 0.0D));
    }
}
