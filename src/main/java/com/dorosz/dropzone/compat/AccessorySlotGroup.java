package com.dorosz.dropzone.compat;

import java.util.function.IntPredicate;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

public record AccessorySlotGroup(
        String id,
        Component name,
        Supplier<IItemHandlerModifiable> stacks,
        @Nullable ResourceLocation emptyIcon,
        boolean renderToggleable,
        IntPredicate renderVisible
) {
    public static final IItemHandlerModifiable NO_STACKS = new ItemStackHandler(0);
}
