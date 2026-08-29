package com.dorosz.dropzone.homebase;

import java.util.Optional;
import java.util.function.Predicate;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class AssignedStorage {
    private AssignedStorage() {}

    public static Optional<Container> resolveChest(CompanionEntity companion) {
        Optional<BlockPos> chestPos = companion.getHomeChestPos();
        if (chestPos.isEmpty()) {
            return Optional.empty();
        }
        if (companion.getHomeDimension() == null || !companion.level().dimension().equals(companion.getHomeDimension())) {
            return Optional.empty();
        }
        Level level = companion.level();
        BlockPos pos = chestPos.get();
        if (!level.isAreaLoaded(pos, 0)) {
            return Optional.empty();
        }
        if (level.getBlockEntity(pos) instanceof Container container) {
            return Optional.of(container);
        }
        return Optional.empty();
    }

    public static ItemStack insert(Container destination, ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remaining = stack.copy();

        for (int slot = 0; slot < destination.getContainerSize() && !remaining.isEmpty(); slot++) {
            ItemStack existing = destination.getItem(slot);
            if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, remaining) || !destination.canPlaceItem(slot, remaining)) {
                continue;
            }
            int room = destination.getMaxStackSize(existing) - existing.getCount();
            if (room <= 0) {
                continue;
            }
            int moved = Math.min(room, remaining.getCount());
            existing.grow(moved);
            destination.setItem(slot, existing);
            remaining.shrink(moved);
        }

        for (int slot = 0; slot < destination.getContainerSize() && !remaining.isEmpty(); slot++) {
            if (!destination.getItem(slot).isEmpty() || !destination.canPlaceItem(slot, remaining)) {
                continue;
            }
            int moved = Math.min(destination.getMaxStackSize(remaining), remaining.getCount());
            ItemStack placed = remaining.copy();
            placed.setCount(moved);
            destination.setItem(slot, placed);
            remaining.shrink(moved);
        }

        destination.setChanged();
        return remaining;
    }

    public static void depositAll(CompanionEntity companion, Container destination) {
        depositAll(companion, destination, stack -> false);
    }

    public static void depositAll(CompanionEntity companion, Container destination, Predicate<ItemStack> reserve) {
        SimpleContainer cargo = companion.getInventory();
        for (int slot = 0; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (stack.isEmpty() || reserve.test(stack)) {
                continue;
            }
            ItemStack remainder = insert(destination, stack);
            cargo.setItem(slot, remainder);
        }
    }
}
