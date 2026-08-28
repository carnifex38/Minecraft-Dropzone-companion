package com.dorosz.dropzone.inventory;

import javax.annotation.Nullable;

import com.mojang.datafixers.util.Pair;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class LivingEquipmentSlot extends Slot {
    private final LivingEntity owner;
    private final EquipmentSlot equipmentSlot;
    @Nullable
    private final ResourceLocation emptyIcon;

    public LivingEquipmentSlot(
            Container container, LivingEntity owner, EquipmentSlot equipmentSlot, int index, int x, int y, @Nullable ResourceLocation emptyIcon
    ) {
        super(container, index, x, y);
        this.owner = owner;
        this.equipmentSlot = equipmentSlot;
        this.emptyIcon = emptyIcon;
    }

    @Override
    public void setByPlayer(ItemStack newStack, ItemStack oldStack) {

        this.owner.onEquipItem(this.equipmentSlot, oldStack, newStack);
        super.setByPlayer(newStack, oldStack);
    }

    @Override
    public int getMaxStackSize() {

        return this.equipmentSlot.isArmor() ? 1 : super.getMaxStackSize();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {

        return this.equipmentSlot.isArmor() ? this.equipmentSlot == this.owner.getEquipmentSlotForItem(stack) : super.mayPlace(stack);
    }

    @Nullable
    @Override
    public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {

        return this.emptyIcon != null ? Pair.of(InventoryMenu.BLOCK_ATLAS, this.emptyIcon) : super.getNoItemIcon();
    }
}
