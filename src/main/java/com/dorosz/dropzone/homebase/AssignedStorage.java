package com.dorosz.dropzone.homebase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

public final class AssignedStorage {
    private AssignedStorage() {}

    public static Optional<Container> resolveChest(CompanionEntity companion) {
        Optional<BlockPos> chestPos = companion.getHomeChestPos();
        if (chestPos.isEmpty() || companion.getHomeDimension() == null
                || !companion.level().dimension().equals(companion.getHomeDimension())) {
            return Optional.empty();
        }
        return resolveContainerAt(companion.level(), chestPos.get());
    }

    public static Optional<Container> resolveContainerAt(Level level, BlockPos pos) {
        if (!level.isAreaLoaded(pos, 0)) {
            return Optional.empty();
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock chestBlock) {
            return Optional.ofNullable(ChestBlock.getContainer(chestBlock, state, level, pos, false));
        }
        if (level.getBlockEntity(pos) instanceof Container container) {
            return Optional.of(container);
        }
        return Optional.empty();
    }

    public static boolean isSameContainer(Level level, BlockPos first, BlockPos second) {
        if (first.equals(second)) {
            return true;
        }
        BlockState state = level.getBlockState(first);
        if (!(state.getBlock() instanceof ChestBlock) || !state.hasProperty(ChestBlock.TYPE) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
            return false;
        }
        return first.relative(ChestBlock.getConnectedDirection(state)).equals(second);
    }

    public static List<ItemStack> depositableCargo(CompanionEntity companion, Predicate<ItemStack> keepInCargo) {
        SimpleContainer cargo = companion.getInventory();
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (!stack.isEmpty() && !keepInCargo.test(stack)) {
                stacks.add(stack);
            }
        }
        return stacks;
    }

    public static boolean canAcceptAny(Container destination, List<ItemStack> stacks) {
        if (stacks.isEmpty()) {
            return false;
        }
        for (int slot = 0; slot < destination.getContainerSize(); slot++) {
            ItemStack existing = destination.getItem(slot);
            if (existing.isEmpty()) {
                return true;
            }
            if (existing.getCount() >= destination.getMaxStackSize(existing)) {
                continue;
            }
            for (ItemStack stack : stacks) {
                if (ItemStack.isSameItemSameComponents(existing, stack)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static ItemStack insert(Container destination, ItemStack stack) {
        return insert(destination, stack, 0, destination.getContainerSize());
    }

    public static ItemStack insert(Container destination, ItemStack stack, int fromSlot, int toSlotExclusive) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remaining = stack.copy();

        for (int slot = fromSlot; slot < toSlotExclusive && !remaining.isEmpty(); slot++) {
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

        for (int slot = fromSlot; slot < toSlotExclusive && !remaining.isEmpty(); slot++) {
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

    public static ItemStack insertIntoCargo(CompanionEntity companion, ItemStack stack) {
        SimpleContainer cargo = companion.getInventory();
        return insert(cargo, stack, CompanionEntity.HOTBAR_SIZE, cargo.getContainerSize());
    }

    public static boolean depositCargo(CompanionEntity companion, Container destination) {
        return depositCargo(companion, destination, stack -> false);
    }

    public static boolean depositCargo(CompanionEntity companion, Container destination, Predicate<ItemStack> keepInCargo) {
        SimpleContainer cargo = companion.getInventory();
        boolean depositedAny = false;
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (stack.isEmpty() || keepInCargo.test(stack)) {
                continue;
            }
            int before = stack.getCount();
            ItemStack remainder = insert(destination, stack);
            cargo.setItem(slot, remainder);
            if (remainder.getCount() < before) {
                depositedAny = true;
            }
        }
        return depositedAny;
    }

    public static ItemStack extract(Container source, Item item, int maxCount) {
        return extract(source, item, maxCount, 0, source.getContainerSize());
    }

    public static ItemStack extract(Container source, Item item, int maxCount, int fromSlot, int toSlotExclusive) {
        ItemStack result = ItemStack.EMPTY;
        for (int slot = fromSlot; slot < toSlotExclusive && result.getCount() < maxCount; slot++) {
            ItemStack stack = source.getItem(slot);
            if (stack.isEmpty() || !stack.is(item)) {
                continue;
            }
            int take = Math.min(maxCount - result.getCount(), stack.getCount());
            if (result.isEmpty()) {
                result = stack.copyWithCount(take);
            } else {
                result.grow(take);
            }
            stack.shrink(take);
        }
        source.setChanged();
        return result;
    }

    public static ItemStack extractFromCargo(CompanionEntity companion, Item item, int maxCount) {
        SimpleContainer cargo = companion.getInventory();
        return extract(cargo, item, maxCount, CompanionEntity.HOTBAR_SIZE, cargo.getContainerSize());
    }

    public static boolean hasInCargo(CompanionEntity companion, Item item) {
        SimpleContainer cargo = companion.getInventory();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (!stack.isEmpty() && stack.is(item)) {
                return true;
            }
        }
        return false;
    }

    public static int countItem(Container container, Item item) {
        int total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (!stack.isEmpty() && stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public static Map<Item, Integer> containerCounts(Container container) {
        return counts(container, 0, container.getContainerSize());
    }

    public static Map<Item, Integer> cargoCounts(CompanionEntity companion) {
        SimpleContainer cargo = companion.getInventory();
        return counts(cargo, CompanionEntity.HOTBAR_SIZE, cargo.getContainerSize());
    }

    private static Map<Item, Integer> counts(Container container, int fromSlot, int toSlotExclusive) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (int slot = fromSlot; slot < toSlotExclusive; slot++) {
            ItemStack stack = container.getItem(slot);
            if (!stack.isEmpty()) {
                counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    public static boolean hasItem(Container container, Item item) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (!stack.isEmpty() && stack.is(item)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasCargoToDeposit(CompanionEntity companion) {
        return hasCargoToDeposit(companion, stack -> false);
    }

    public static boolean hasCargoToDeposit(CompanionEntity companion, Predicate<ItemStack> keepInCargo) {
        SimpleContainer cargo = companion.getInventory();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (!stack.isEmpty() && !keepInCargo.test(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isCargoFull(CompanionEntity companion) {
        SimpleContainer cargo = companion.getInventory();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (stack.isEmpty() || stack.getCount() < cargo.getMaxStackSize(stack)) {
                return false;
            }
        }
        return true;
    }
}
