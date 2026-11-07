package com.dorosz.dropzone.inventory;

import com.dorosz.dropzone.compat.AccessorySlotGroup;

import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.SlotItemHandler;

public final class AccessorySlot extends SlotItemHandler {
    private final AccessorySlotGroup group;
    private final int indexInGroup;

    AccessorySlot(AccessorySlotGroup group, IItemHandlerModifiable handler, int indexInGroup, int x, int y) {
        super(handler, indexInGroup, x, y);
        this.group = group;
        this.indexInGroup = indexInGroup;
        if (group.emptyIcon() != null) {
            this.setBackground(InventoryMenu.BLOCK_ATLAS, group.emptyIcon());
        }
    }

    public AccessorySlotGroup group() {
        return this.group;
    }

    public int indexInGroup() {
        return this.indexInGroup;
    }
}
