package com.dorosz.dropzone.ai.woodcutting;

import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class WoodCuttingJobBehavior implements WorkJobBehavior {
    @Override
    public boolean isActive(CompanionEntity companion) {
        return CompanionWoodCuttingController.isActive(companion);
    }

    @Override
    public void onGainControl(CompanionEntity companion) {
        CompanionWoodCuttingController.onGainControl(companion);
    }

    @Override
    public void tick(CompanionEntity companion) {
        CompanionWoodCuttingController.tick(companion);
    }

    @Override
    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionWoodCuttingController.onLoseControl(companion, reason);
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        CompanionWoodCuttingController.debugReset(companion);
    }

    @Override
    public boolean isReservedCargo(CompanionEntity companion, ItemStack stack) {
        return companion.isJobEnabled(WorkJob.WOOD_CUTTING) && CompanionWoodCuttingController.isReplantableSapling(stack);
    }

    @Override
    public Class<? extends Item> preferredTool(CompanionEntity companion) {
        return AxeItem.class;
    }
}
