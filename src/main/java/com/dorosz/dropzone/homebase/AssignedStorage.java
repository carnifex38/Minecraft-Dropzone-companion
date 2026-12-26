package com.dorosz.dropzone.homebase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

import com.dorosz.dropzone.entity.CompanionBackpacks;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.items.IItemHandler;

public final class AssignedStorage {
    private AssignedStorage() {}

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
        CompanionBackpacks.storage(companion).ifPresent(backpack -> HandlerCargo.collectDepositable(backpack, keepInCargo, stacks));
        return stacks;
    }

    public static List<ItemStack> cargoStacks(CompanionEntity companion) {
        return depositableCargo(companion, stack -> false);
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

    public static List<ItemStack> leftoverAfterInserting(Container destination, List<ItemStack> stacks) {
        SimpleContainer shadow = new SimpleContainer(destination.getContainerSize());
        for (int slot = 0; slot < destination.getContainerSize(); slot++) {
            shadow.setItem(slot, destination.getItem(slot).copy());
        }
        List<ItemStack> leftover = new ArrayList<>();
        for (ItemStack stack : stacks) {
            ItemStack remainder = insert(shadow, stack);
            if (!remainder.isEmpty()) {
                leftover.add(remainder);
            }
        }
        return leftover;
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
        ItemStack remaining = stack;
        Optional<IItemHandler> backpack = CompanionBackpacks.storage(companion);
        if (backpack.isPresent()) {
            remaining = HandlerCargo.insert(backpack.get(), remaining);
            if (remaining.isEmpty()) {
                return ItemStack.EMPTY;
            }
        }
        SimpleContainer cargo = companion.getInventory();
        return insert(cargo, remaining, CompanionEntity.HOTBAR_SIZE, cargo.getContainerSize());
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
        Optional<IItemHandler> backpack = CompanionBackpacks.storage(companion);
        if (backpack.isPresent() && HandlerCargo.deposit(backpack.get(), destination, keepInCargo)) {
            depositedAny = true;
        }
        return depositedAny;
    }

    public static boolean isPlainMaterial(ItemStack stack) {
        return !stack.isEnchanted() && !stack.isDamaged() && !stack.has(DataComponents.CUSTOM_NAME);
    }

    public static ItemStack extract(Container source, Item item, int maxCount) {
        return extract(source, item, maxCount, 0, source.getContainerSize());
    }

    public static ItemStack extractMaterial(Container source, Item item, int maxCount) {
        return extract(source, item, maxCount, 0, source.getContainerSize(), AssignedStorage::isPlainMaterial);
    }

    public static ItemStack extract(Container source, Item item, int maxCount, int fromSlot, int toSlotExclusive) {
        return extract(source, item, maxCount, fromSlot, toSlotExclusive, stack -> true);
    }

    private static ItemStack extract(Container source, Item item, int maxCount, int fromSlot, int toSlotExclusive, Predicate<ItemStack> usable) {
        ItemStack result = ItemStack.EMPTY;
        for (int slot = fromSlot; slot < toSlotExclusive && result.getCount() < maxCount; slot++) {
            ItemStack stack = source.getItem(slot);
            if (stack.isEmpty() || !stack.is(item) || !usable.test(stack)) {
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
        return extractFromCargo(companion, item, maxCount, stack -> true);
    }

    public static ItemStack extractMaterialFromCargo(CompanionEntity companion, Item item, int maxCount) {
        return extractFromCargo(companion, item, maxCount, AssignedStorage::isPlainMaterial);
    }

    private static ItemStack extractFromCargo(CompanionEntity companion, Item item, int maxCount, Predicate<ItemStack> usable) {
        SimpleContainer cargo = companion.getInventory();
        ItemStack result = extract(cargo, item, maxCount, CompanionEntity.HOTBAR_SIZE, cargo.getContainerSize(), usable);
        if (result.getCount() >= maxCount) {
            return result;
        }
        Optional<IItemHandler> backpack = CompanionBackpacks.storage(companion);
        if (backpack.isEmpty()) {
            return result;
        }
        ItemStack fromBackpack = HandlerCargo.extract(backpack.get(), item, maxCount - result.getCount(), usable);
        if (fromBackpack.isEmpty()) {
            return result;
        }
        if (result.isEmpty()) {
            return fromBackpack;
        }
        result.grow(fromBackpack.getCount());
        return result;
    }

    public static boolean hasInCargo(CompanionEntity companion, Item item) {
        SimpleContainer cargo = companion.getInventory();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (!stack.isEmpty() && stack.is(item)) {
                return true;
            }
        }
        return CompanionBackpacks.storage(companion).map(backpack -> HandlerCargo.has(backpack, item)).orElse(false);
    }

    public static boolean hasInHotbar(CompanionEntity companion, Item item) {
        SimpleContainer inventory = companion.getInventory();
        for (int slot = 0; slot < CompanionEntity.HOTBAR_SIZE; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.is(item)) {
                return true;
            }
        }
        return false;
    }

    public static ItemStack extractFromHotbar(CompanionEntity companion, Item item, int maxCount) {
        return extract(companion.getInventory(), item, maxCount, 0, CompanionEntity.HOTBAR_SIZE);
    }

    public static int countItem(Container container, Item item) {
        return countItem(container, item, stack -> true);
    }

    public static int countMaterial(Container container, Item item) {
        return countItem(container, item, AssignedStorage::isPlainMaterial);
    }

    private static int countItem(Container container, Item item, Predicate<ItemStack> usable) {
        int total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (!stack.isEmpty() && stack.is(item) && usable.test(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public static Map<Item, Integer> containerCounts(Container container) {
        return counts(container, 0, container.getContainerSize(), stack -> true);
    }

    public static Map<Item, Integer> containerMaterialCounts(Container container) {
        return counts(container, 0, container.getContainerSize(), AssignedStorage::isPlainMaterial);
    }

    public static Map<Item, Integer> cargoCounts(CompanionEntity companion) {
        return cargoCounts(companion, stack -> true);
    }

    public static Map<Item, Integer> cargoMaterialCounts(CompanionEntity companion) {
        return cargoCounts(companion, AssignedStorage::isPlainMaterial);
    }

    private static Map<Item, Integer> cargoCounts(CompanionEntity companion, Predicate<ItemStack> usable) {
        SimpleContainer cargo = companion.getInventory();
        Map<Item, Integer> counts = counts(cargo, CompanionEntity.HOTBAR_SIZE, cargo.getContainerSize(), usable);
        CompanionBackpacks.storage(companion).ifPresent(backpack -> HandlerCargo.addCounts(backpack, counts, usable));
        return counts;
    }

    private static Map<Item, Integer> counts(Container container, int fromSlot, int toSlotExclusive, Predicate<ItemStack> usable) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (int slot = fromSlot; slot < toSlotExclusive; slot++) {
            ItemStack stack = container.getItem(slot);
            if (!stack.isEmpty() && usable.test(stack)) {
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
        return CompanionBackpacks.storage(companion).map(backpack -> HandlerCargo.hasDepositable(backpack, keepInCargo)).orElse(false);
    }

    public static boolean isCargoFull(CompanionEntity companion) {
        SimpleContainer cargo = companion.getInventory();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (stack.isEmpty() || stack.getCount() < cargo.getMaxStackSize(stack)) {
                return false;
            }
        }
        return CompanionBackpacks.storage(companion).map(HandlerCargo::isFull).orElse(true);
    }
}
