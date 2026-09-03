package com.dorosz.dropzone.ai.fishing;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

public final class RodSupplyController {
    private RodSupplyController() {}

    private static final int WITHDRAW_TIMEOUT_TICKS = 600;

    public static boolean tick(CompanionEntity companion, int ticksElapsed, ChestVisit visit) {
        return ChestTripController.tick(companion, ticksElapsed, WITHDRAW_TIMEOUT_TICKS, visit, chest -> {
            ItemStack extracted = AssignedStorage.extract(chest, Items.FISHING_ROD, 1);
            if (extracted.isEmpty()) {
                return;
            }
            ItemStack previousRod = companion.getItemBySlot(EquipmentSlot.MAINHAND);
            companion.setItemSlot(EquipmentSlot.MAINHAND, extracted);
            if (previousRod.isEmpty()) {
                return;
            }
            ItemStack remainder = AssignedStorage.insert(chest, previousRod);
            if (remainder.isEmpty()) {
                return;
            }
            ItemStack cargoRemainder = AssignedStorage.insertIntoCargo(companion, remainder);
            if (!cargoRemainder.isEmpty()) {
                Block.popResource(companion.level(), companion.blockPosition(), cargoRemainder);
            }
        });
    }
}
