package com.dorosz.dropzone.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.Supplier;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.compat.AccessoryIntegration;
import com.dorosz.dropzone.compat.AccessorySlotGroup;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

public final class CompanionAccessories {
    public static final String BACK_SLOT = "back";

    private static volatile AccessoryIntegration integration = AccessoryIntegration.NONE;

    private CompanionAccessories() {}

    public static AccessoryIntegration integration() {
        return integration;
    }

    public static void install(AccessoryIntegration accessoryIntegration) {
        integration = accessoryIntegration;
    }

    public static void uninstall(AccessoryIntegration accessoryIntegration) {
        if (integration == accessoryIntegration) {
            integration = AccessoryIntegration.NONE;
        }
    }

    public static boolean isPresent() {
        return integration != AccessoryIntegration.NONE;
    }

    public static List<AccessorySlotGroup> slotGroups(LivingEntity wearer) {
        AccessoryIntegration current = integration;
        if (current == AccessoryIntegration.NONE) {
            return List.of();
        }
        try {
            List<AccessorySlotGroup> groups = new ArrayList<>();
            for (AccessorySlotGroup group : current.slotGroups(wearer)) {
                groups.add(guarded(current, group));
            }
            return groups;
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return List.of();
        }
    }

    public static List<ItemStack> wornIn(LivingEntity wearer, String slotId) {
        AccessoryIntegration current = integration;
        if (current == AccessoryIntegration.NONE) {
            return List.of();
        }
        try {
            return current.wornIn(wearer, slotId);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return List.of();
        }
    }

    public static boolean equip(LivingEntity wearer, String slotId, ItemStack stack) {
        AccessoryIntegration current = integration;
        if (current == AccessoryIntegration.NONE) {
            return false;
        }
        try {
            return current.equip(wearer, slotId, stack);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return false;
        }
    }

    public static void setRenderVisible(LivingEntity wearer, String slotId, int index, boolean visible) {
        AccessoryIntegration current = integration;
        if (current == AccessoryIntegration.NONE) {
            return;
        }
        try {
            current.setRenderVisible(wearer, slotId, index, visible);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
        }
    }

    public static void fail(Throwable failure) {
        fail(integration, failure);
    }

    private static AccessorySlotGroup guarded(AccessoryIntegration source, AccessorySlotGroup group) {
        Supplier<IItemHandlerModifiable> stacks = group.stacks();
        IntPredicate renderVisible = group.renderVisible();
        return new AccessorySlotGroup(
                group.id(),
                group.name(),
                () -> {
                    try {
                        return stacks.get();
                    } catch (RuntimeException | LinkageError failure) {
                        fail(source, failure);
                        return AccessorySlotGroup.NO_STACKS;
                    }
                },
                group.emptyIcon(),
                group.renderToggleable(),
                index -> {
                    try {
                        return renderVisible.test(index);
                    } catch (RuntimeException | LinkageError failure) {
                        fail(source, failure);
                        return true;
                    }
                }
        );
    }

    private static void fail(AccessoryIntegration failed, Throwable failure) {
        if (failed == AccessoryIntegration.NONE || integration != failed) {
            return;
        }
        integration = AccessoryIntegration.NONE;
        Dropzone.LOGGER.warn("[dropzone] the accessory integration failed and is disabled; companions fall back to their own equipment", failure);
    }
}
