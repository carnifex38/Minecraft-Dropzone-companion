package com.dorosz.dropzone.ai.farming;

import java.util.Optional;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ContainerAnimation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class FieldSupplyController {
    private FieldSupplyController() {}

    private static final double SPEED_MODIFIER = 1.0D;
    private static final double ARRIVAL_DISTANCE_SQR = 4.0D;
    private static final int WITHDRAW_TIMEOUT_TICKS = 600;
    private static final int WITHDRAW_STACK_CAP = 64;

    public static final int WITHDRAW_RETRY_COOLDOWN_TICKS = 200;

    public static boolean tick(CompanionEntity companion, int ticksElapsed, Item neededItem, CompanionFarmingState state) {
        Optional<BlockPos> chestPos = companion.getHomeChestPos();
        if (chestPos.isEmpty()) {
            return true;
        }
        BlockPos pos = chestPos.get();
        if (state.chestOpenedAtTick() >= 0) {
            if (ticksElapsed - state.chestOpenedAtTick() >= ContainerAnimation.LID_HOLD_TICKS) {
                ContainerAnimation.close(companion.level(), pos);
                state.setChestOpenedAtTick(-1);
                return true;
            }
            return false;
        }
        if (companion.distanceToSqr(Vec3.atBottomCenterOf(pos)) <= ARRIVAL_DISTANCE_SQR) {
            ContainerAnimation.open(companion.level(), pos);
            AssignedStorage.resolveChest(companion).ifPresent(chest -> tryWithdraw(companion, neededItem, chest));
            state.setChestOpenedAtTick(ticksElapsed);
            return false;
        }
        if (companion.getNavigation().isDone()) {
            companion.getNavigation().moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, SPEED_MODIFIER);
        }
        return ticksElapsed >= WITHDRAW_TIMEOUT_TICKS;
    }

    private static void tryWithdraw(CompanionEntity companion, Item neededItem, Container chest) {
        ItemStack extracted = AssignedStorage.extract(chest, neededItem, WITHDRAW_STACK_CAP);
        if (extracted.isEmpty()) {
            return;
        }
        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, extracted);
        if (!remainder.isEmpty()) {
            AssignedStorage.insert(chest, remainder);
        }
    }
}
