package com.dorosz.dropzone.ai.mining;

import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;

public final class MiningJobBehavior implements WorkJobBehavior {
    @Override
    public boolean isActive(CompanionEntity companion) {
        return CompanionMiningController.isActive(companion);
    }

    @Override
    public void onGainControl(CompanionEntity companion) {
        CompanionMiningController.onGainControl(companion);
    }

    @Override
    public void tick(CompanionEntity companion) {
        CompanionMiningController.tick(companion);
    }

    @Override
    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionMiningController.onLoseControl(companion, reason);
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        CompanionMiningController.debugReset(companion);
    }

    @Override
    public boolean isReservedCargo(CompanionEntity companion, ItemStack stack) {
        return companion.isJobEnabled(WorkJob.MINING) && stack.getItem() instanceof DiggerItem;
    }

    @Override
    public Class<? extends Item> preferredTool(CompanionEntity companion) {
        return PickaxeItem.class;
    }
}
