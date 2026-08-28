package com.dorosz.dropzone.inventory;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.ticks.ContainerSingleItem;

public class EquipmentSlotContainer implements ContainerSingleItem {
    private final LivingEntity owner;
    private final EquipmentSlot slot;

    public EquipmentSlotContainer(LivingEntity owner, EquipmentSlot slot) {
        this.owner = owner;
        this.slot = slot;
    }

    @Override
    public ItemStack getTheItem() {
        return this.owner.getItemBySlot(this.slot);
    }

    @Override
    public void setTheItem(ItemStack stack) {
        this.owner.setItemSlot(this.slot, stack);
    }

    @Override
    public void setChanged() {

    }

    @Override
    public boolean stillValid(Player player) {
        return player.canInteractWithEntity(this.owner, 4.0);
    }
}
