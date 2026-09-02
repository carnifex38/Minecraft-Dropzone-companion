package com.dorosz.dropzone.ai.mining;

import java.util.Optional;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.worksite.StaircaseMaterials;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

public final class StaircaseSupplyController {
    private StaircaseSupplyController() {}

    private static final double SPEED_MODIFIER = 1.0D;
    private static final double ARRIVAL_DISTANCE_SQR = 4.0D;
    private static final int WITHDRAW_TIMEOUT_TICKS = 600;
    private static final int WITHDRAW_STACK_CAP = 64;

    public static final int WITHDRAW_RETRY_COOLDOWN_TICKS = 200;

    public static boolean tick(CompanionEntity companion, int ticksElapsed, @Nullable Block currentMaterial, Consumer<Block> onMaterialFound) {
        Optional<BlockPos> chestPos = companion.getHomeChestPos();
        if (chestPos.isEmpty()) {
            return true;
        }
        BlockPos pos = chestPos.get();
        if (companion.distanceToSqr(Vec3.atBottomCenterOf(pos)) <= ARRIVAL_DISTANCE_SQR) {
            AssignedStorage.resolveChest(companion).ifPresent(chest -> withdrawFrom(companion, currentMaterial, onMaterialFound, chest));
            return true;
        }
        if (companion.getNavigation().isDone()) {
            companion.getNavigation().moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, SPEED_MODIFIER);
        }
        return ticksElapsed >= WITHDRAW_TIMEOUT_TICKS;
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
