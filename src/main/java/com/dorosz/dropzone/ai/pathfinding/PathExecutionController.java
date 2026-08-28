package com.dorosz.dropzone.ai.pathfinding;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class PathExecutionController {

    private static final double MIN_RUNUP_DISTANCE_SQR = 0.35D * 0.35D;

    private static final double LANDING_SUCCESS_RADIUS_SQR = 1.2D * 1.2D;

    private static final double GRAVITY = 0.08D;
    private static final double VERTICAL_DRAG = 0.98D;
    private static final double JUMP_INITIAL_VERTICAL_VELOCITY = 0.42D;

    private static final double AIRBORNE_TICKS_SAFETY_MARGIN = 0.8D;

    private static final double MAX_SPEED_FACTOR = 1.25D;

    private static final int MAX_AIRBORNE_TICKS = 24;

    private final Mob mob;
    private final JumpFailureTracker failureTracker;
    private boolean jumpTriggered;
    @Nullable
    private BlockPos jumpFrom;
    @Nullable
    private BlockPos jumpTo;

    @Nullable
    private BlockPos lastLandingPos;

    private int jumpAirborneTicks;

    public PathExecutionController(Mob mob, JumpFailureTracker failureTracker) {
        this.mob = mob;
        this.failureTracker = failureTracker;
    }

    public boolean tick(@Nullable Path path) {
        if (this.jumpTriggered) {
            if (this.mob.onGround()) {
                this.jumpTriggered = false;
                this.jumpAirborneTicks = 0;
                this.mob.setSprinting(false);

                this.mob.setDeltaMovement(0.0, this.mob.getDeltaMovement().y, 0.0);

                Vec3 targetCenter = Vec3.atBottomCenterOf(this.jumpTo);
                double landedDistance = Math.sqrt(this.mob.position().distanceToSqr(targetCenter));
                boolean landedOk = landedDistance * landedDistance <= LANDING_SUCCESS_RADIUS_SQR;
                if (DebugSettings.isPathDebugEnabled()) {
                    Dropzone.LOGGER.info(
                            "[dropzone] jump landed {}: from={} to={} actualPos={} distanceFromTarget={}",
                            landedOk ? "OK" : "FAILED",
                            this.jumpFrom, this.jumpTo,
                            this.mob.position(), String.format("%.2f", landedDistance)
                    );
                }
                setDebugStatus((landedOk ? "Landed OK, " : "MISSED! ") + String.format("%.2fm off target", landedDistance));
                if (!landedOk) {
                    this.failureTracker.recordFailure(this.jumpFrom, this.jumpTo);
                    return true;
                }

                this.mob.setPos(targetCenter.x, this.mob.getY(), targetCenter.z);

                this.lastLandingPos = this.jumpTo;
                return false;
            }

            this.mob.resetFallDistance();
            this.jumpAirborneTicks++;
            if (this.jumpAirborneTicks > MAX_AIRBORNE_TICKS) {
                this.jumpTriggered = false;
                this.jumpAirborneTicks = 0;
                this.mob.setSprinting(false);
                if (DebugSettings.isPathDebugEnabled()) {
                    Dropzone.LOGGER.info(
                            "[dropzone] jump ABORTED (airborne too long, likely missed): from={} to={} "
                                    + "mobPos={}",
                            this.jumpFrom, this.jumpTo, this.mob.position()
                    );
                }
                setDebugStatus("MISSED! (still falling after " + MAX_AIRBORNE_TICKS + " ticks)");
                this.failureTracker.recordFailure(this.jumpFrom, this.jumpTo);
                return true;
            }
            return false;
        }

        if (path == null || path.isDone()) {
            this.mob.setSprinting(false);
            setDebugStatus(null);
            return false;
        }

        int nextIndex = path.getNextNodeIndex();
        boolean currentIsJump = isJumpEdge(path, nextIndex);

        boolean nextIsJump = isJumpEdge(path, nextIndex + 1);
        this.mob.setSprinting(currentIsJump || nextIsJump);

        if (!currentIsJump) {

            this.lastLandingPos = null;
            if (nextIsJump) {
                setDebugStatus("Sprinting toward jump...");
            } else {
                setDebugStatus(null);
            }
            return false;
        }

        Node from = path.getNode(nextIndex - 1);
        Node to = path.getNode(nextIndex);

        if (!this.mob.onGround()) {
            return false;
        }

        BlockPos candidateFrom = new BlockPos(from.x, from.y, from.z);
        BlockPos candidateTo = new BlockPos(to.x, to.y, to.z);
        Vec3 takeoffCenter = Vec3.atBottomCenterOf(candidateFrom);
        Vec3 landingCenter = Vec3.atBottomCenterOf(candidateTo);
        double distFromTakeoffSqr = this.mob.position().distanceToSqr(takeoffCenter);

        boolean chainedFromLastLanding = candidateFrom.equals(this.lastLandingPos);

        if (!chainedFromLastLanding && distFromTakeoffSqr < MIN_RUNUP_DISTANCE_SQR) {

            setDebugStatus("Building run-up...");
            return false;
        }

        if (this.mob.position().distanceToSqr(landingCenter) < distFromTakeoffSqr) {

            if (DebugSettings.isPathDebugEnabled()) {
                Dropzone.LOGGER.info(
                        "[dropzone] jump SKIPPED (already past this edge): from={} to={} mobPos={}",
                        candidateFrom, candidateTo, this.mob.position()
                );
            }
            setDebugStatus("Already past edge, waiting...");
            return false;
        }

        BlockPos groundBelowLanding = candidateTo.below();
        if (!this.mob.level().getBlockState(groundBelowLanding).isSolidRender(this.mob.level(), groundBelowLanding)) {
            this.failureTracker.recordFailure(candidateFrom, candidateTo);
            return true;
        }

        this.mob.setPos(takeoffCenter.x, this.mob.getY(), takeoffCenter.z);

        double dx = candidateTo.getX() - candidateFrom.getX();
        double dz = candidateTo.getZ() - candidateFrom.getZ();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);

        int dropHeight = candidateFrom.getY() - candidateTo.getY();
        double assumedAirborneTicks = simulateAirborneTicks(dropHeight) * AIRBORNE_TICKS_SAFETY_MARGIN;
        double requiredSpeed = horizontalDistance / assumedAirborneTicks;
        double maxSpeed = requiredSpeed * MAX_SPEED_FACTOR;
        double dirX = dx / horizontalDistance;
        double dirZ = dz / horizontalDistance;
        Vec3 currentVelocity = this.mob.getDeltaMovement();
        double currentSpeedTowardTarget = currentVelocity.x * dirX + currentVelocity.z * dirZ;
        double clampedSpeed = Math.min(Math.max(currentSpeedTowardTarget, requiredSpeed), maxSpeed);
        this.mob.setDeltaMovement(dirX * clampedSpeed, currentVelocity.y, dirZ * clampedSpeed);

        float jumpYaw = (float) (Mth.atan2(dz, dx) * 180.0F / (float) Math.PI) - 90.0F;
        this.mob.setYRot(jumpYaw);
        this.mob.setYHeadRot(jumpYaw);

        this.mob.setSprinting(false);

        boolean boosted = currentSpeedTowardTarget < requiredSpeed;
        boolean capped = currentSpeedTowardTarget > maxSpeed;
        if (DebugSettings.isPathDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] jump triggered: from={} to={} horizontalDistance={} dropHeight={} "
                            + "assumedAirborneTicks={} requiredSpeed={} maxSpeed={} currentSpeedTowardTarget={} "
                            + "launchSpeed={} boosted={} capped={} mobPos={}",
                    candidateFrom, candidateTo,
                    String.format("%.2f", horizontalDistance), dropHeight,
                    String.format("%.2f", assumedAirborneTicks), String.format("%.3f", requiredSpeed),
                    String.format("%.3f", maxSpeed), String.format("%.3f", currentSpeedTowardTarget),
                    String.format("%.3f", clampedSpeed), boosted, capped,
                    this.mob.position()
            );
        }
        setDebugStatus(String.format(
                "JUMP! dist=%.1f req=%.2f cur=%.2f%s",
                horizontalDistance, requiredSpeed, currentSpeedTowardTarget,
                boosted ? " (boosted)" : capped ? " (capped)" : ""
        ));

        this.lastLandingPos = null;
        this.jumpFrom = candidateFrom;
        this.jumpTo = candidateTo;
        this.jumpAirborneTicks = 0;
        this.mob.resetFallDistance();
        this.mob.getJumpControl().jump();
        this.jumpTriggered = true;
        return false;
    }

    private static boolean isJumpEdge(Path path, int index) {
        if (index <= 0 || index >= path.getNodeCount()) {
            return false;
        }
        Node from = path.getNode(index - 1);
        Node to = path.getNode(index);
        return Math.max(Math.abs(to.x - from.x), Math.abs(to.z - from.z)) >= 2;
    }

    private static int simulateAirborneTicks(int dropHeight) {
        double y = 0.0;
        double vy = JUMP_INITIAL_VERTICAL_VELOCITY;
        int ticks = 0;
        int maxTicks = 100;
        while (ticks < maxTicks) {
            ticks++;
            vy = (vy - GRAVITY) * VERTICAL_DRAG;
            y += vy;
            if (y <= -dropHeight) {
                return ticks;
            }
        }
        return maxTicks;
    }

    private void setDebugStatus(@Nullable String text) {
        if (!DebugSettings.isPathDebugEnabled()) {
            if (this.mob.isCustomNameVisible()) {
                this.mob.setCustomNameVisible(false);
            }
            return;
        }
        if (text == null) {
            this.mob.setCustomNameVisible(false);
        } else {
            this.mob.setCustomName(Component.literal(text));
            this.mob.setCustomNameVisible(true);
        }
    }
}
