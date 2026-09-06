package com.dorosz.dropzone.ai.cooking;

import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.item.ItemStack;

public final class CookingJobBehavior implements WorkJobBehavior {
    @Override
    public boolean isActive(CompanionEntity companion) {
        return CompanionCookingController.isActive(companion);
    }

    @Override
    public void onGainControl(CompanionEntity companion) {
    }

    @Override
    public void tick(CompanionEntity companion) {
        CompanionCookingController.tick(companion);
    }

    @Override
    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionCookingController.onLoseControl(companion, reason);
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        CompanionCookingController.debugReset(companion);
    }

    @Override
    public boolean isReservedCargo(CompanionEntity companion, ItemStack stack) {
        return CompanionCookingController.isReservedSupply(companion, stack);
    }
}
