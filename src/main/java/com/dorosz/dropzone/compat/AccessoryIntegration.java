package com.dorosz.dropzone.compat;

import java.util.List;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public interface AccessoryIntegration {

    AccessoryIntegration NONE = new AccessoryIntegration() {};

    default List<AccessorySlotGroup> slotGroups(LivingEntity wearer) {
        return List.of();
    }

    default List<ItemStack> wornIn(LivingEntity wearer, String slotId) {
        return List.of();
    }

    default boolean equip(LivingEntity wearer, String slotId, ItemStack stack) {
        return false;
    }

    default void setRenderVisible(LivingEntity wearer, String slotId, int index, boolean visible) {}
}
