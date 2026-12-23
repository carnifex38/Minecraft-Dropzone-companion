package com.dorosz.dropzone.ai.combat;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.hazard.DangerZones;
import com.dorosz.dropzone.ai.pathfinding.CompanionMoveControl;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.phys.Vec3;

public final class CompanionSteering {

    private static final float BACK_OFF_INPUT = 0.5F;
    private static final double BACK_OFF_SPEED_MODIFIER = 0.6D;
    private static final int LOOKAHEAD_STEPS = 3;
    private static final double[] CANDIDATE_OFFSETS_DEGREES = {0.0D, 45.0D, -45.0D, 90.0D, -90.0D};

    private CompanionSteering() {}

    static double bearingAwayFrom(CompanionEntity companion, net.minecraft.world.entity.Entity threat) {
        return Math.toDegrees(Math.atan2(companion.getZ() - threat.getZ(), companion.getX() - threat.getX()));
    }

    @Nullable
    public static Vec3 firstOpenHeading(CompanionEntity companion, double bisectorDegrees) {
        NodeEvaluator evaluator = companion.getNavigation().getNodeEvaluator();
        PathfindingContext context = evaluator == null ? null : new PathfindingContext(companion.level(), companion);
        Vec3 best = null;
        int bestOpenSteps = 0;
        for (double offset : CANDIDATE_OFFSETS_DEGREES) {
            double radians = Math.toRadians(bisectorDegrees + offset);
            Vec3 candidate = new Vec3(Math.cos(radians), 0.0D, Math.sin(radians));
            int openSteps = evaluator == null ? LOOKAHEAD_STEPS : openStepsAlong(companion, evaluator, context, candidate);
            if (openSteps == LOOKAHEAD_STEPS) {
                return candidate;
            }
            if (openSteps > bestOpenSteps) {
                bestOpenSteps = openSteps;
                best = candidate;
            }
        }
        return best;
    }

    static void backOff(CompanionEntity companion, Vec3 heading, float intensity) {
        steerAlong(companion, heading, BACK_OFF_INPUT * intensity, BACK_OFF_SPEED_MODIFIER);
    }

    static void walkBack(CompanionEntity companion, Vec3 heading, float intensity) {
        float walkingInput = (float) companion.getAttributeValue(Attributes.MOVEMENT_SPEED);
        steerAlong(companion, heading, walkingInput * intensity, 1.0D);
    }

    private static void steerAlong(CompanionEntity companion, Vec3 heading, float input, double speedModifier) {
        float yawRadians = companion.getYRot() * ((float) Math.PI / 180.0F);
        double sin = Mth.sin(yawRadians);
        double cos = Mth.cos(yawRadians);
        float forward = (float) ((heading.z * cos - heading.x * sin) * input);
        float strafe = (float) ((heading.x * cos + heading.z * sin) * input);
        if (companion.getMoveControl() instanceof CompanionMoveControl control) {
            control.strafeAtSpeed(forward, strafe, speedModifier);
        } else {
            companion.getMoveControl().strafe(forward, strafe);
        }
    }

    private static int openStepsAlong(CompanionEntity companion, NodeEvaluator evaluator, PathfindingContext context, Vec3 direction) {
        int y = companion.getBlockY();
        int openSteps = 0;
        for (int step = 1; step <= LOOKAHEAD_STEPS; step++) {
            int x = Mth.floor(companion.getX() + direction.x * step);
            int z = Mth.floor(companion.getZ() + direction.z * step);
            int standingY = standingLevel(evaluator, context, x, y, z);
            if (standingY == Integer.MIN_VALUE || DangerZones.reachesCell(companion.level(), new BlockPos(x, standingY, z))) {
                break;
            }
            y = standingY;
            openSteps++;
        }
        return openSteps;
    }

    private static int standingLevel(NodeEvaluator evaluator, PathfindingContext context, int x, int y, int z) {
        PathType flat = evaluator.getPathType(context, x, y, z);
        if (flat == PathType.WALKABLE) {
            return y;
        }
        if (evaluator.getPathType(context, x, y + 1, z) == PathType.WALKABLE
                && context.getPathTypeFromState(x, y + 2, z) == PathType.OPEN) {
            return y + 1;
        }
        if (flat == PathType.OPEN && evaluator.getPathType(context, x, y - 1, z) == PathType.WALKABLE) {
            return y - 1;
        }
        return Integer.MIN_VALUE;
    }
}
