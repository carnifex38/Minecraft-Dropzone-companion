package com.dorosz.dropzone.homebase;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.dorosz.dropzone.entity.CompanionBackpacks;

import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

final class HandlerCargo {
    private static final int MOVES_PER_SLOT = 64;

    private HandlerCargo() {}

    static ItemStack insert(IItemHandler handler, ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return guarded(() -> ItemHandlerHelper.insertItemStacked(handler, stack.copy(), false), stack);
    }

    static ItemStack extract(IItemHandler handler, Item item, int maxCount, Predicate<ItemStack> usable) {
        ItemStack result = ItemStack.EMPTY;
        for (int slot = 0; slot < slots(handler) && result.getCount() < maxCount; slot++) {
            if (!stackIn(handler, slot).is(item) || !usable.test(stackIn(handler, slot))) {
                continue;
            }
            while (result.getCount() < maxCount) {
                ItemStack taken = withdraw(handler, slot, maxCount - result.getCount(), false);
                if (taken.isEmpty()) {
                    break;
                }
                if (result.isEmpty()) {
                    result = taken;
                } else {
                    result.grow(taken.getCount());
                }
            }
        }
        return result;
    }

    static boolean has(IItemHandler handler, Item item) {
        for (int slot = 0; slot < slots(handler); slot++) {
            if (stackIn(handler, slot).is(item) && isExtractable(handler, slot)) {
                return true;
            }
        }
        return false;
    }

    static void addCounts(IItemHandler handler, Map<Item, Integer> counts, Predicate<ItemStack> usable) {
        for (int slot = 0; slot < slots(handler); slot++) {
            ItemStack stack = stackIn(handler, slot);
            if (!stack.isEmpty() && usable.test(stack) && isExtractable(handler, slot)) {
                counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
    }

    static void collectDepositable(IItemHandler handler, Predicate<ItemStack> keepInCargo, List<ItemStack> into) {
        for (int slot = 0; slot < slots(handler); slot++) {
            ItemStack stack = stackIn(handler, slot);
            if (!stack.isEmpty() && !keepInCargo.test(stack) && isExtractable(handler, slot)) {
                into.add(stack.copy());
            }
        }
    }

    static boolean hasDepositable(IItemHandler handler, Predicate<ItemStack> keepInCargo) {
        for (int slot = 0; slot < slots(handler); slot++) {
            ItemStack stack = stackIn(handler, slot);
            if (!stack.isEmpty() && !keepInCargo.test(stack) && isExtractable(handler, slot)) {
                return true;
            }
        }
        return false;
    }

    static boolean deposit(IItemHandler handler, Container destination, Predicate<ItemStack> keepInCargo) {
        boolean depositedAny = false;
        for (int slot = 0; slot < slots(handler); slot++) {
            for (int move = 0; move < MOVES_PER_SLOT; move++) {
                ItemStack stack = stackIn(handler, slot);
                if (stack.isEmpty() || keepInCargo.test(stack)) {
                    break;
                }
                ItemStack offered = withdraw(handler, slot, stack.getCount(), true);
                if (offered.isEmpty()) {
                    break;
                }
                ItemStack remainder = AssignedStorage.insert(destination, offered);
                int moved = offered.getCount() - remainder.getCount();
                if (moved <= 0) {
                    break;
                }
                ItemStack taken = withdraw(handler, slot, moved, false);
                int shortfall = moved - taken.getCount();
                if (shortfall > 0) {
                    AssignedStorage.extract(destination, offered.getItem(), shortfall);
                }
                if (taken.isEmpty()) {
                    break;
                }
                depositedAny = true;
                if (!remainder.isEmpty()) {
                    break;
                }
            }
        }
        return depositedAny;
    }

    static boolean isFull(IItemHandler handler) {
        for (int slot = 0; slot < slots(handler); slot++) {
            ItemStack stack = stackIn(handler, slot);
            if (stack.isEmpty() || canTakeMoreOf(handler, slot, stack)) {
                return false;
            }
        }
        return true;
    }

    private static int slots(IItemHandler handler) {
        return guarded(handler::getSlots, 0);
    }

    private static ItemStack stackIn(IItemHandler handler, int slot) {
        return guarded(() -> handler.getStackInSlot(slot), ItemStack.EMPTY);
    }

    private static ItemStack withdraw(IItemHandler handler, int slot, int amount, boolean simulate) {
        return guarded(() -> handler.extractItem(slot, amount, simulate), ItemStack.EMPTY);
    }

    private static boolean isExtractable(IItemHandler handler, int slot) {
        return !withdraw(handler, slot, 1, true).isEmpty();
    }

    private static boolean canTakeMoreOf(IItemHandler handler, int slot, ItemStack stack) {
        return guarded(() -> handler.insertItem(slot, stack.copyWithCount(1), true).isEmpty(), false);
    }

    private static <T> T guarded(Supplier<T> action, T fallback) {
        try {
            return action.get();
        } catch (RuntimeException | LinkageError failure) {
            CompanionBackpacks.fail(failure);
            return fallback;
        }
    }
}
