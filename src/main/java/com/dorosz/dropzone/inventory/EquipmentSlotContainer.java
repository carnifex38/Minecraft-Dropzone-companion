package com.dorosz.dropzone.inventory;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.ticks.ContainerSingleItem;

/**
 * Exposes one of a LivingEntity's real equipment slots (mainhand/offhand/armor - backed by
 * getItemBySlot/setItemSlot, not a separate storage inventory) as a single-item Container, so
 * a menu Slot can read/write it through the normal vanilla Container API.
 *
 * Mirrors AbstractHorse.bodyArmorAccess exactly (a private anonymous ContainerSingleItem
 * wrapping getBodyArmorItem/setBodyArmorItem for the one BODY slot a horse has) - generalized
 * here to any EquipmentSlot/owner pair since a humanoid companion needs six of these
 * (mainhand, offhand, head, chest, legs, feet), not one. ContainerSingleItem itself
 * (net.minecraft.world.ticks.ContainerSingleItem) only requires getTheItem()/setTheItem() -
 * every other Container method (getItem, setItem, isEmpty, clearContent, ...) has a working
 * default implementation built on those two, verified by reading the interface directly.
 */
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
        // No separate "changed" bookkeeping needed - getItemBySlot/setItemSlot already read
        // and write the entity's live equipment state directly, there's nothing to sync here
        // beyond what setItemSlot itself already does. Matches bodyArmorAccess's own no-op.
    }

    @Override
    public boolean stillValid(Player player) {
        return player.canInteractWithEntity(this.owner, 4.0);
    }
}
