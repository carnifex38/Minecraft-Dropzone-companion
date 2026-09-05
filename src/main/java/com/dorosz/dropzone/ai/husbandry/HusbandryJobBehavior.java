package com.dorosz.dropzone.ai.husbandry;

import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.item.ItemStack;

public final class HusbandryJobBehavior implements WorkJobBehavior {
    @Override
    public boolean isActive(CompanionEntity companion) {
        return CompanionHusbandryController.isActive(companion);
    }

    @Override
    public boolean isReservedCargo(CompanionEntity companion, ItemStack stack) {
        return CompanionHusbandryController.isReservedBreedingFeed(companion, stack) || CompanionHusbandryController.isReservedMilkingBucket(companion, stack);
    }

    @Override
    public void onGainControl(CompanionEntity companion) {
        CompanionHusbandryController.onGainControl(companion);
    }

    @Override
    public void tick(CompanionEntity companion) {
        CompanionHusbandryController.tick(companion);
    }

    @Override
    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionHusbandryController.onLoseControl(companion, reason);
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        CompanionHusbandryController.debugReset(companion);
    }
}
