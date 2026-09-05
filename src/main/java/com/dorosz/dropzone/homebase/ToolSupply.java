package com.dorosz.dropzone.homebase;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public final class ToolSupply {
    private ToolSupply() {}

    private static final int FETCH_TIMEOUT_TICKS = 600;

    public static boolean hasOrCanFetch(CompanionEntity companion, Class<? extends Item> toolClass) {
        if (companion.hasToolType(toolClass)) {
            return true;
        }
        if (!(companion.level() instanceof ServerLevel level) || ChestTripController.isOnCooldown(level, companion.lastToolFetchTick())) {
            return false;
        }
        return StorageNetwork.findSource(companion, level, container -> containsTool(container, toolClass)).isPresent();
    }

    public static boolean beginFetchRoute(CompanionEntity companion, ServerLevel level, ChestVisit visit, Class<? extends Item> toolClass) {
        return StorageNetwork.beginWithdrawRoute(companion, level, visit, container -> containsTool(container, toolClass));
    }

    public static boolean tick(CompanionEntity companion, int ticksElapsed, Class<? extends Item> toolClass, ChestVisit visit) {
        return ChestTripController.tick(companion, ticksElapsed, FETCH_TIMEOUT_TICKS, visit, chest -> takeTool(companion, chest, toolClass));
    }

    private static boolean containsTool(Container container, Class<? extends Item> toolClass) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (!stack.isEmpty() && toolClass.isInstance(stack.getItem())) {
                return true;
            }
        }
        return false;
    }

    private static void takeTool(CompanionEntity companion, Container chest, Class<? extends Item> toolClass) {
        int bestSlot = -1;
        int bestRemainingUses = -1;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.isEmpty() || !toolClass.isInstance(stack.getItem())) {
                continue;
            }
            int remainingUses = stack.getMaxDamage() - stack.getDamageValue();
            if (remainingUses > bestRemainingUses) {
                bestSlot = slot;
                bestRemainingUses = remainingUses;
            }
        }
        if (bestSlot < 0) {
            return;
        }
        ItemStack tool = chest.removeItem(bestSlot, 1);
        chest.setChanged();
        equip(companion, chest, tool);
    }

    private static void equip(CompanionEntity companion, Container chest, ItemStack tool) {
        for (int slot = 0; slot < CompanionEntity.HOTBAR_SIZE; slot++) {
            if (companion.getInventory().getItem(slot).isEmpty()) {
                companion.getInventory().setItem(slot, tool);
                return;
            }
        }
        ItemStack displaced = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        companion.setItemSlot(EquipmentSlot.MAINHAND, tool);
        if (displaced.isEmpty()) {
            return;
        }
        ItemStack remainder = AssignedStorage.insert(chest, displaced);
        if (!remainder.isEmpty()) {
            remainder = AssignedStorage.insertIntoCargo(companion, remainder);
        }
        if (!remainder.isEmpty()) {
            Block.popResource(companion.level(), companion.blockPosition(), remainder);
        }
    }
}
