package com.dorosz.dropzone.homebase;

import java.util.Optional;
import java.util.function.Consumer;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.phys.Vec3;

public final class ChestTripController {
    private ChestTripController() {}

    private static final double SPEED_MODIFIER = 1.0D;
    private static final double ARRIVAL_DISTANCE_SQR = 4.0D;

    public static final int WITHDRAW_RETRY_COOLDOWN_TICKS = 200;

    public static boolean tick(
            CompanionEntity companion, int ticksElapsed, int timeoutTicks, ChestVisit visit, Consumer<Container> onArrive
    ) {
        if (visit.isOpen()) {
            if (ticksElapsed - visit.openedAtTick() >= ContainerAnimation.LID_HOLD_TICKS) {
                ContainerAnimation.close(companion.level(), visit.pos());
                visit.clear();
                return true;
            }
            return false;
        }
        Optional<BlockPos> chestPos = companion.getHomeChestPos();
        if (chestPos.isEmpty()) {
            return true;
        }
        BlockPos pos = chestPos.get();
        if (companion.distanceToSqr(Vec3.atBottomCenterOf(pos)) <= ARRIVAL_DISTANCE_SQR) {
            ContainerAnimation.open(companion.level(), pos);
            AssignedStorage.resolveChest(companion).ifPresent(onArrive);
            visit.open(pos, ticksElapsed);
            return false;
        }
        if (companion.getNavigation().isDone()) {
            companion.getNavigation().moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, SPEED_MODIFIER);
        }
        return ticksElapsed >= timeoutTicks;
    }

    public static void abandon(CompanionEntity companion, ChestVisit visit) {
        if (visit.isOpen()) {
            ContainerAnimation.close(companion.level(), visit.pos());
            visit.clear();
        }
    }

    public static boolean isOnCooldown(ServerLevel level, long lastAttemptTick) {
        return lastAttemptTick != Long.MIN_VALUE && level.getGameTime() - lastAttemptTick < WITHDRAW_RETRY_COOLDOWN_TICKS;
    }
}
