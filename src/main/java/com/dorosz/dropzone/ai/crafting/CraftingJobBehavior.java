package com.dorosz.dropzone.ai.crafting;

import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.item.ItemStack;

public final class CraftingJobBehavior implements WorkJobBehavior {
    @Override
    public boolean isActive(CompanionEntity companion) {
        return CompanionCraftingController.isActive(companion);
    }

    @Override
    public void onGainControl(CompanionEntity companion) {
    }

    @Override
    public void tick(CompanionEntity companion) {
        CompanionCraftingController.tick(companion);
    }

    @Override
    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionCraftingController.onLoseControl(companion, reason);
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        CompanionCraftingController.debugReset(companion);
    }

    @Override
    public boolean isReservedCargo(CompanionEntity companion, ItemStack stack) {
        return CompanionCraftingController.isReservedMaterial(companion, stack);
    }
}
