package com.dorosz.dropzone.inventory;

import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.IntSupplier;

import com.dorosz.dropzone.entity.CompanionBackpacks;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

final class BackpackWindowHandler implements IItemHandlerModifiable {
    private final CompanionEntity companion;
    private final IntSupplier scrollRow;

    BackpackWindowHandler(CompanionEntity companion, IntSupplier scrollRow) {
        this.companion = companion;
        this.scrollRow = scrollRow;
    }

    private <T> T onPack(int window, BiFunction<IItemHandlerModifiable, Integer, T> operation, T closed) {
        Optional<IItemHandlerModifiable> pack = CompanionBackpacks.contents(this.companion);
        if (pack.isEmpty()) {
            return closed;
        }
        int index = this.scrollRow.getAsInt() * CompanionMenu.BACKPACK_COLUMNS + window;
        IItemHandlerModifiable handler = pack.get();
        if (window < 0 || window >= CompanionMenu.BACKPACK_WINDOW_SLOTS || index < 0 || index >= handler.getSlots()) {
            return closed;
        }
        try {
            return operation.apply(handler, index);
        } catch (RuntimeException | LinkageError failure) {
            CompanionBackpacks.fail(failure);
            return closed;
        }
    }

    @Override
    public int getSlots() {
        return CompanionMenu.BACKPACK_WINDOW_SLOTS;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return this.onPack(slot, IItemHandler::getStackInSlot, ItemStack.EMPTY);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        this.onPack(slot, (handler, index) -> {
            handler.setStackInSlot(index, stack);
            return Boolean.TRUE;
        }, Boolean.FALSE);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return this.onPack(slot, (handler, index) -> handler.insertItem(index, stack, simulate), stack);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return this.onPack(slot, (handler, index) -> handler.extractItem(index, amount, simulate), ItemStack.EMPTY);
    }

    @Override
    public int getSlotLimit(int slot) {
        return this.onPack(slot, IItemHandler::getSlotLimit, 0);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return this.onPack(slot, (handler, index) -> handler.isItemValid(index, stack), false);
    }
}
