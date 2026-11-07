package com.dorosz.dropzone.inventory;

import java.util.function.IntPredicate;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.SlotItemHandler;

final class BackpackWindowSlot extends SlotItemHandler {
    private final int windowIndex;
    private final IntPredicate windowSlotActive;

    BackpackWindowSlot(IItemHandlerModifiable handler, int windowIndex, int x, int y, IntPredicate windowSlotActive) {
        super(handler, windowIndex, x, y);
        this.windowIndex = windowIndex;
        this.windowSlotActive = windowSlotActive;
    }

    @Override
    public boolean isActive() {
        return this.windowSlotActive.test(this.windowIndex);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        IItemHandler handler = this.getItemHandler();
        ItemStack current = handler.getStackInSlot(this.windowIndex);
        int probeSize = Math.max(handler.getSlotLimit(this.windowIndex), stack.getMaxStackSize());
        int accepted = probeSize - handler.insertItem(this.windowIndex, stack.copyWithCount(probeSize), true).getCount();
        if (current.isEmpty()) {
            return accepted;
        }
        return ItemStack.isSameItemSameComponents(current, stack) ? current.getCount() + accepted : current.getCount();
    }

    @Override
    public void setChanged() {
        IItemHandlerModifiable handler = (IItemHandlerModifiable) this.getItemHandler();
        handler.setStackInSlot(this.windowIndex, handler.getStackInSlot(this.windowIndex));
    }
}
