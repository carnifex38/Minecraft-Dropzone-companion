package com.dorosz.dropzone.ai.work;

import java.util.Optional;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

public final class CompanionBreakController {
    private CompanionBreakController() {}

    private static final double SPEED_MODIFIER = 1.0D;
    private static final int DEPOSIT_TIMEOUT_TICKS = 600;

    public static void startBreak(CompanionEntity companion) {
        companion.setBreakEndsAtTick(companion.level().getGameTime() + companion.getBreakDurationTicks());
    }

    public static boolean canAttemptDeposit(CompanionEntity companion) {
        return companion.isOnBreak() && AssignedStorage.hasCargoToDeposit(companion, stack -> isReservedCargo(companion, stack))
                && AssignedStorage.resolveChest(companion).isPresent();
    }

    public static void beginDepositTrip(CompanionEntity companion) {
        Optional<BlockPos> chestPos = companion.getHomeChestPos();
        if (chestPos.isEmpty()) {
            return;
        }
        BlockPos pos = chestPos.get();
        companion.getNavigation().moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, SPEED_MODIFIER);
    }

    public static boolean tickDepositTrip(CompanionEntity companion, int ticksElapsed, ChestVisit visit) {
        return ChestTripController.tick(companion, ticksElapsed, DEPOSIT_TIMEOUT_TICKS, visit,
                chest -> AssignedStorage.depositCargo(companion, chest, stack -> isReservedCargo(companion, stack)));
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
