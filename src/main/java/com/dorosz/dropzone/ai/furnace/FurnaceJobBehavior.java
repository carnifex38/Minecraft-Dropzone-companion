package com.dorosz.dropzone.ai.furnace;

import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.item.ItemStack;

public final class FurnaceJobBehavior implements WorkJobBehavior {
    private final FurnaceWorkController controller;

    public FurnaceJobBehavior(FurnaceWorkProfile profile) {
        this.controller = new FurnaceWorkController(profile);
    }

    public FurnaceWorkController controller() {
        return this.controller;
    }

    @Override
    public boolean isActive(CompanionEntity companion) {
        return this.controller.isActive(companion);
    }

    @Override
    public void onGainControl(CompanionEntity companion) {
    }

    @Override
    public void tick(CompanionEntity companion) {
        this.controller.tick(companion);
    }

    @Override
    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        this.controller.onLoseControl(companion, reason);
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        this.controller.debugReset(companion);
    }

    @Override
    public boolean isReservedCargo(CompanionEntity companion, ItemStack stack) {
        return this.controller.isReservedSupply(companion, stack);
    }
}
