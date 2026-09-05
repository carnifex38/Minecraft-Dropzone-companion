package com.dorosz.dropzone.ai.work;

import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.homebase.StandingSpots;
import com.dorosz.dropzone.homebase.StorageNetwork;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class CompanionBreakController {
    private CompanionBreakController() {}

    private static final double SPEED_MODIFIER = 1.0D;
    private static final int DEPOSIT_TIMEOUT_TICKS = 600;

    public static void startBreak(CompanionEntity companion) {
        companion.setBreakEndsAtTick(companion.level().getGameTime() + companion.getBreakDurationTicks());
    }

    public static boolean canAttemptDeposit(CompanionEntity companion) {
        return companion.isOnBreak() && hasDepositWork(companion);
    }

    public static boolean hasDepositWork(CompanionEntity companion) {
        return companion.level() instanceof ServerLevel level
                && AssignedStorage.hasCargoToDeposit(companion, stack -> isReservedCargo(companion, stack))
                && StorageNetwork.hasDepositTarget(companion, level);
    }

    public static void beginDepositTrip(CompanionEntity companion, ChestVisit visit) {
        visit.clear();
        visit.endRoute();
        if (routeToDepositTarget(companion, visit)) {
            Vec3 target = StandingSpots.approachTarget(companion, visit.currentTarget());
            companion.getNavigation().moveTo(target.x, target.y, target.z, SPEED_MODIFIER);
        }
    }

    public static boolean tickDepositTrip(CompanionEntity companion, int ticksElapsed, ChestVisit visit) {
        if (!visit.isOpen() && !visit.hasRoute() && !routeToDepositTarget(companion, visit)) {
            return true;
        }
        return ChestTripController.tick(companion, ticksElapsed, DEPOSIT_TIMEOUT_TICKS, visit,
                chest -> AssignedStorage.depositCargo(companion, chest, stack -> isReservedCargo(companion, stack)));
    }

    private static boolean routeToDepositTarget(CompanionEntity companion, ChestVisit visit) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return false;
        }
        Optional<BlockPos> target = StorageNetwork.depositTarget(companion, level, stack -> isReservedCargo(companion, stack));
        target.ifPresent(pos -> visit.beginRoute(List.of(pos)));
        return target.isPresent();
    }

    public static boolean isReservedCargo(CompanionEntity companion, ItemStack stack) {
        for (WorkJob job : WorkJob.values()) {
            WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(job);
            if (behavior != null && behavior.isReservedCargo(companion, stack)) {
                return true;
            }
        }
        return false;
    }
}
