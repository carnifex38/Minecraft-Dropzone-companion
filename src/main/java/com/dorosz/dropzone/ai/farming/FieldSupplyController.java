package com.dorosz.dropzone.ai.farming;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class FieldSupplyController {
    private FieldSupplyController() {}

    private static final int WITHDRAW_TIMEOUT_TICKS = 600;
    private static final int WITHDRAW_STACK_CAP = 64;

    public static boolean tick(CompanionEntity companion, int ticksElapsed, Item neededItem, ChestVisit visit) {
        return ChestTripController.tick(companion, ticksElapsed, WITHDRAW_TIMEOUT_TICKS, visit, chest -> {
            ItemStack extracted = AssignedStorage.extract(chest, neededItem, WITHDRAW_STACK_CAP);
            if (extracted.isEmpty()) {
                return;
            }
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, extracted);
            if (!remainder.isEmpty()) {
                AssignedStorage.insert(chest, remainder);
            }
        });
    }
}
