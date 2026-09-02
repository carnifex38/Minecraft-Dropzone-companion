package com.dorosz.dropzone.ai.mining;

import java.util.function.Consumer;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.worksite.StaircaseMaterials;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public final class StaircaseSupplyController {
    private StaircaseSupplyController() {}

    private static final int WITHDRAW_TIMEOUT_TICKS = 600;
    private static final int WITHDRAW_STACK_CAP = 64;

    public static boolean tick(
            CompanionEntity companion, int ticksElapsed, @Nullable Block currentMaterial, Consumer<Block> onMaterialFound, ChestVisit visit
    ) {
        return ChestTripController.tick(companion, ticksElapsed, WITHDRAW_TIMEOUT_TICKS, visit,
                chest -> withdrawFrom(companion, currentMaterial, onMaterialFound, chest));
    }

    private static void withdrawFrom(CompanionEntity companion, @Nullable Block currentMaterial, Consumer<Block> onMaterialFound, Container chest) {
        if (currentMaterial != null && tryWithdraw(companion, currentMaterial, chest)) {
            return;
        }
        StaircaseMaterials.selectMaterial(chest, 0, chest.getContainerSize())
                .filter(block -> tryWithdraw(companion, block, chest))
                .ifPresent(onMaterialFound);
    }

    private static boolean tryWithdraw(CompanionEntity companion, Block material, Container chest) {
        ItemStack extracted = AssignedStorage.extract(chest, material.asItem(), WITHDRAW_STACK_CAP);
        if (extracted.isEmpty()) {
            return false;
        }
        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, extracted);
        if (!remainder.isEmpty()) {
            AssignedStorage.insert(chest, remainder);
        }
        return true;
    }
}
