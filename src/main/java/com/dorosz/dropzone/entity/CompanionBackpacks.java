package com.dorosz.dropzone.entity;

import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.compat.BackpackIntegration;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

public final class CompanionBackpacks {

    private static volatile BackpackIntegration integration = BackpackIntegration.NONE;

    private CompanionBackpacks() {}

    public static BackpackIntegration integration() {
        return integration;
    }

    public static void install(BackpackIntegration backpackIntegration) {
        integration = backpackIntegration;
    }

    public static void uninstall(BackpackIntegration backpackIntegration) {
        if (integration == backpackIntegration) {
            integration = BackpackIntegration.NONE;
        }
    }

    public static boolean isPresent() {
        return integration != BackpackIntegration.NONE;
    }

    public static ItemStack worn(LivingEntity wearer) {
        BackpackIntegration current = integration;
        if (current == BackpackIntegration.NONE) {
            return ItemStack.EMPTY;
        }
        try {
            for (ItemStack accessory : CompanionAccessories.wornIn(wearer, CompanionAccessories.BACK_SLOT)) {
                if (current.isBackpack(accessory)) {
                    return accessory;
                }
            }
            ItemStack chest = wearer.getItemBySlot(EquipmentSlot.CHEST);
            return !chest.isEmpty() && current.isBackpack(chest) ? chest : ItemStack.EMPTY;
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return ItemStack.EMPTY;
        }
    }

    public static Optional<IItemHandler> storage(LivingEntity wearer) {
        BackpackIntegration current = integration;
        if (current == BackpackIntegration.NONE) {
            return Optional.empty();
        }
        ItemStack backpack = worn(wearer);
        if (backpack.isEmpty()) {
            return Optional.empty();
        }
        try {
            return current.storage(backpack);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return Optional.empty();
        }
    }

    public static Optional<IItemHandlerModifiable> contents(LivingEntity wearer) {
        BackpackIntegration current = integration;
        if (current == BackpackIntegration.NONE) {
            return Optional.empty();
        }
        ItemStack backpack = worn(wearer);
        if (backpack.isEmpty()) {
            return Optional.empty();
        }
        try {
            return current.contents(backpack);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return Optional.empty();
        }
    }

    public static boolean open(ServerPlayer viewer, LivingEntity wearer) {
        BackpackIntegration current = integration;
        ItemStack backpack = worn(wearer);
        if (current == BackpackIntegration.NONE || backpack.isEmpty()) {
            return false;
        }
        try {
            return current.open(viewer, wearer, backpack);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return false;
        }
    }

    public static void fail(Throwable failure) {
        fail(integration, failure);
    }

    private static void fail(BackpackIntegration failed, Throwable failure) {
        if (failed == BackpackIntegration.NONE || integration != failed) {
            return;
        }
        integration = BackpackIntegration.NONE;
        Dropzone.LOGGER.warn("[dropzone] the backpack integration failed and is disabled; companions fall back to their own cargo", failure);
    }
}
