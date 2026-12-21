package com.dorosz.dropzone.ai.work;

import java.util.List;
import java.util.function.Predicate;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.homebase.StandingSpots;
import com.dorosz.dropzone.homebase.StorageNetwork;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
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
        if (!(companion.level() instanceof ServerLevel level)) {
            return false;
        }
        Predicate<ItemStack> reserved = stack -> isReservedCargo(companion, stack);
        return AssignedStorage.hasCargoToDeposit(companion, reserved) && StorageNetwork.hasDepositTarget(companion, level, reserved);
    }

    public static void beginDepositTrip(CompanionEntity companion, ChestVisit visit) {
        visit.clear();
        visit.endRoute();
        if (planDepositRoute(companion, visit)) {
            Vec3 target = StandingSpots.approachTarget(companion, visit.currentTarget());
            companion.getNavigation().moveTo(target.x, target.y, target.z, SPEED_MODIFIER);
        }
    }

    public static boolean tickDepositTrip(CompanionEntity companion, int ticksElapsed, ChestVisit visit) {
        if (!visit.isOpen() && !visit.hasRoute() && !planDepositRoute(companion, visit)) {
            return true;
        }
        return ChestTripController.tick(companion, ticksElapsed, DEPOSIT_TIMEOUT_TICKS, visit, chest -> depositCargoAtStop(companion, visit, chest));
    }

    public static void depositCargoAtStop(CompanionEntity companion, ChestVisit visit, Container chest) {
        Predicate<ItemStack> reserved = stack -> isReservedCargo(companion, stack);
        Predicate<ItemStack> keep = companion.level() instanceof ServerLevel level
                ? StorageNetwork.keepAtChest(companion, level, visit.currentTarget(), reserved)
                : reserved;
        AssignedStorage.depositCargo(companion, chest, keep);
    }

    private static boolean planDepositRoute(CompanionEntity companion, ChestVisit visit) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return false;
        }
        List<BlockPos> route = StorageNetwork.depositRoute(companion, level, stack -> isReservedCargo(companion, stack));
        if (route.isEmpty()) {
            return false;
        }
        visit.beginRoute(route);
        return true;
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
