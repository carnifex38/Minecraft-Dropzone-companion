package com.dorosz.dropzone.inventory;

import java.util.function.Supplier;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

final class LiveAccessoryHandler implements IItemHandlerModifiable {
    private final Supplier<IItemHandlerModifiable> source;

    LiveAccessoryHandler(Supplier<IItemHandlerModifiable> source) {
        this.source = source;
    }

    private boolean inRange(IItemHandlerModifiable live, int slot) {
        return slot >= 0 && slot < live.getSlots();
    }

    @Override
    public int getSlots() {
        return this.source.get().getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        IItemHandlerModifiable live = this.source.get();
        return inRange(live, slot) ? live.getStackInSlot(slot) : ItemStack.EMPTY;
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        IItemHandlerModifiable live = this.source.get();
        if (inRange(live, slot)) {
            live.setStackInSlot(slot, stack);
        }
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        IItemHandlerModifiable live = this.source.get();
        return inRange(live, slot) ? live.insertItem(slot, stack, simulate) : stack;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        IItemHandlerModifiable live = this.source.get();
        return inRange(live, slot) ? live.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        IItemHandlerModifiable live = this.source.get();
        return inRange(live, slot) ? live.getSlotLimit(slot) : 0;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        IItemHandlerModifiable live = this.source.get();
        return inRange(live, slot) && live.isItemValid(slot, stack);
    }
}
