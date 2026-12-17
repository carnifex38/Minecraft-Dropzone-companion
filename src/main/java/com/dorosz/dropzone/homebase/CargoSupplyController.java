package com.dorosz.dropzone.homebase;

import java.util.Map;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class CargoSupplyController {
    private CargoSupplyController() {}

    private static final int WITHDRAW_TIMEOUT_TICKS = 600;
    public static final int WITHDRAW_STACK_CAP = 64;

    public static boolean tick(CompanionEntity companion, int ticksElapsed, Item neededItem, ChestVisit visit) {
        return ChestTripController.tick(
                companion, ticksElapsed, WITHDRAW_TIMEOUT_TICKS, visit, chest -> withdraw(companion, chest, neededItem, WITHDRAW_STACK_CAP)
        );
    }

    public static boolean tick(CompanionEntity companion, int ticksElapsed, Map<Item, Integer> remainingNeeds, ChestVisit visit) {
        return ChestTripController.tick(companion, ticksElapsed, WITHDRAW_TIMEOUT_TICKS, visit, chest -> {
            remainingNeeds.replaceAll((item, remaining) -> remaining - withdraw(companion, chest, item, remaining));
            remainingNeeds.values().removeIf(remaining -> remaining <= 0);
        });
    }

    private static int withdraw(CompanionEntity companion, Container chest, Item item, int maxCount) {
        ItemStack extracted = AssignedStorage.extract(chest, item, maxCount);
        if (extracted.isEmpty()) {
            return 0;
        }
        int taken = extracted.getCount();
        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, extracted);
        int notFitting = remainder.getCount();
        if (!remainder.isEmpty()) {
            AssignedStorage.insert(chest, remainder);
        }
        return taken - notFitting;
    }
}
