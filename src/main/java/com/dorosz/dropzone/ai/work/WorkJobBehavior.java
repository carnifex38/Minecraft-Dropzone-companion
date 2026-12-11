package com.dorosz.dropzone.ai.work;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public interface WorkJobBehavior {
    boolean isActive(CompanionEntity companion);

    void onGainControl(CompanionEntity companion);

    void tick(CompanionEntity companion);

    void onLoseControl(CompanionEntity companion, ControlLossReason reason);

    default void debugReset(CompanionEntity companion) {}

    default boolean isReservedCargo(CompanionEntity companion, ItemStack stack) {
        return false;
    }

    @Nullable
    default Class<? extends Item> preferredTool(CompanionEntity companion) {
        return null;
    }

    default long idleRecheckTicks() {
        return 0L;
    }
}
