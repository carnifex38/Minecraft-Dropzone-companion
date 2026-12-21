package com.dorosz.dropzone.worksite;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class StackKey {
    private final ItemStack prototype;
    private final int hash;

    private StackKey(ItemStack prototype) {
        this.prototype = prototype;
        this.hash = ItemStack.hashItemAndComponents(prototype);
    }

    public static StackKey of(ItemStack stack) {
        return new StackKey(stack.copyWithCount(1));
    }

    public Item item() {
        return this.prototype.getItem();
    }

    public int maxStack() {
        return this.prototype.getMaxStackSize();
    }

    public ItemStack stackOf(int count) {
        return this.prototype.copyWithCount(count);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof StackKey key && ItemStack.isSameItemSameComponents(this.prototype, key.prototype);
    }

    @Override
    public int hashCode() {
        return this.hash;
    }
}
