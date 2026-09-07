package com.dorosz.dropzone.homebase;

import java.util.Optional;
import java.util.function.Consumer;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public final class ChestTripController {
    private ChestTripController() {}

    private static final double SPEED_MODIFIER = 1.0D;
    private static final double ARRIVAL_DISTANCE = 1.75D;
    private static final double ARRIVAL_DISTANCE_SQR = ARRIVAL_DISTANCE * ARRIVAL_DISTANCE;
    public static final int REPATH_INTERVAL_TICKS = 20;

    public static final int WITHDRAW_RETRY_COOLDOWN_TICKS = 200;

    public static boolean tick(
            CompanionEntity companion, int ticksElapsed, int timeoutTicks, ChestVisit visit, Consumer<Container> onArrive
    ) {
        if (visit.isOpen()) {
            companion.getLookControl().setLookAt(Vec3.atCenterOf(visit.pos()));
            if (ticksElapsed - visit.openedAtTick() >= ContainerAnimation.LID_HOLD_TICKS) {
                ContainerAnimation.close(companion.level(), visit.pos());
                visit.clear();
                return finishStop(visit, ticksElapsed);
            }
            return false;
        }
        BlockPos pos = visit.hasRoute() ? visit.currentTarget() : null;
        if (pos == null) {
            visit.endRoute();
            return true;
        }
        if (hasArrivedBeside(companion, pos)) {
            Optional<Container> container = AssignedStorage.resolveContainerAt(companion.level(), pos);
            if (container.isEmpty()) {
                return finishStop(visit, ticksElapsed);
            }
            companion.getNavigation().stop();
            companion.getLookControl().setLookAt(Vec3.atCenterOf(pos));
            ContainerAnimation.open(companion.level(), pos);
            onArrive.accept(container.get());
            visit.open(pos, ticksElapsed);
            return false;
        }
        int ticksAtStop = ticksElapsed - visit.stopStartedTick();
        if (readyToRepath(companion, ticksAtStop)) {
            walkTo(companion, StandingSpots.approachTarget(companion, pos));
        }
        if (ticksAtStop >= timeoutTicks) {
            visit.endRoute();
            return true;
        }
        return false;
    }

    public static boolean readyToRepath(CompanionEntity companion, int ticksSinceApproachStarted) {
        return companion.getNavigation().isDone() && (ticksSinceApproachStarted - 1) % REPATH_INTERVAL_TICKS == 0;
    }

    private static void walkTo(CompanionEntity companion, Vec3 target) {
        Path path = companion.getNavigation().createPath(BlockPos.containing(target), 0);
        if (path != null) {
            companion.getNavigation().moveTo(path, SPEED_MODIFIER);
        } else {
            companion.getNavigation().moveTo(target.x, target.y, target.z, SPEED_MODIFIER);
        }
    }

    private static boolean finishStop(ChestVisit visit, int ticksElapsed) {
        if (visit.hasRoute() && visit.advanceRoute(ticksElapsed)) {
            return false;
        }
        visit.endRoute();
        return true;
    }

    private static boolean hasArrivedBeside(CompanionEntity companion, BlockPos pos) {
        if (companion.distanceToSqr(Vec3.atBottomCenterOf(pos)) > ARRIVAL_DISTANCE_SQR) {
            return false;
        }
        return !StandingSpots.isStandingOnStation(companion) || StandingSpots.findBeside(companion, pos).isEmpty();
    }

    public static void abandon(CompanionEntity companion, ChestVisit visit) {
        if (visit.isOpen()) {
            ContainerAnimation.close(companion.level(), visit.pos());
            visit.clear();
        }
        visit.endRoute();
    }

    public static boolean isOnCooldown(ServerLevel level, long lastAttemptTick) {
        return lastAttemptTick != Long.MIN_VALUE && level.getGameTime() - lastAttemptTick < WITHDRAW_RETRY_COOLDOWN_TICKS;
    }
}
