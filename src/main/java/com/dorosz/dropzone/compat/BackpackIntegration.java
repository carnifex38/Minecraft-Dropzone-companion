package com.dorosz.dropzone.compat;

import java.util.Optional;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

public interface BackpackIntegration {

    BackpackIntegration NONE = new BackpackIntegration() {};

    default boolean isBackpack(ItemStack stack) {
        return false;
    }

    default Optional<IItemHandler> storage(ItemStack backpack) {
        return Optional.empty();
    }

    default Optional<IItemHandlerModifiable> contents(ItemStack backpack) {
        return Optional.empty();
    }

    default boolean open(ServerPlayer viewer, LivingEntity wearer, ItemStack backpack) {
        return false;
    }
}
