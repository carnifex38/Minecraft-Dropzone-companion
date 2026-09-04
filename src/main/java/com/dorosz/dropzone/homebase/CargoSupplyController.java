package com.dorosz.dropzone.homebase;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class CargoSupplyController {
    private CargoSupplyController() {}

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
