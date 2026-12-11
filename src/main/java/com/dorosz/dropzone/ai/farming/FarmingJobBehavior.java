package com.dorosz.dropzone.ai.farming;

import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class FarmingJobBehavior implements WorkJobBehavior {
    @Override
    public boolean isActive(CompanionEntity companion) {
        return CompanionFarmingController.isActive(companion);
    }

    @Override
    public void onGainControl(CompanionEntity companion) {
        CompanionFarmingController.onGainControl(companion);
    }

    @Override
    public void tick(CompanionEntity companion) {
        CompanionFarmingController.tick(companion);
    }

    @Override
    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionFarmingController.onLoseControl(companion, reason);
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        CompanionFarmingController.debugReset(companion);
    }

    @Override
    public boolean isReservedCargo(CompanionEntity companion, ItemStack stack) {
        return companion.isJobEnabled(WorkJob.FARMING) && CompanionFarmingController.isReplantableSeed(companion, stack);
    }

    @Override
    public Class<? extends Item> preferredTool(CompanionEntity companion) {
        return HoeItem.class;
    }

    @Override
    public long idleRecheckTicks() {
        return CompanionFarmingController.IDLE_RECHECK_TICKS;
    }
}
