package com.dorosz.dropzone.ai.courier;

import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.item.ItemStack;

public final class CourierJobBehavior implements WorkJobBehavior {
    @Override
    public boolean isActive(CompanionEntity companion) {
        return CompanionCourierController.isActive(companion);
    }

    @Override
    public void onGainControl(CompanionEntity companion) {
    }

    @Override
    public void tick(CompanionEntity companion) {
        CompanionCourierController.tick(companion);
    }

    @Override
    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionCourierController.onLoseControl(companion, reason);
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        CompanionCourierController.debugReset(companion);
    }

    @Override
    public boolean isReservedCargo(CompanionEntity companion, ItemStack stack) {
        return CompanionCourierController.isReservedGoods(companion, stack);
    }
}
