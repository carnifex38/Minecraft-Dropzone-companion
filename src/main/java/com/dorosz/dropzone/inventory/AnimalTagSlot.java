package com.dorosz.dropzone.inventory;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ranger.ModRangerItems;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class AnimalTagSlot extends Slot {
    private static final ResourceLocation EMPTY_ICON = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "item/empty_slot_animal_tag");

    public AnimalTagSlot(Container container, int index, int x, int y) {
        super(container, index, x, y);
        this.setBackground(InventoryMenu.BLOCK_ATLAS, EMPTY_ICON);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return stack.is(ModRangerItems.ANIMAL_TAG.get());
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}
