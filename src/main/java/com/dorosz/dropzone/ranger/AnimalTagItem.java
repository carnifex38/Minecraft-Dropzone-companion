package com.dorosz.dropzone.ranger;

import java.util.List;
import java.util.Optional;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class AnimalTagItem extends Item {
    public AnimalTagItem(Properties properties) {
        super(properties);
    }

    public static Optional<RegisteredAnimal> registeredAnimal(ItemStack stack) {
        return Optional.ofNullable(stack.get(ModRangerComponents.REGISTERED_ANIMAL.get()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Optional<RegisteredAnimal> registered = registeredAnimal(stack);
        if (registered.isEmpty()) {
            tooltip.add(Component.translatable("item.dropzone.animal_tag.blank").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.translatable("item.dropzone.animal_tag.registered", registered.get().name()).withStyle(ChatFormatting.GRAY));
        tooltip.add(registered.get().typeName().copy().withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("item.dropzone.animal_tag.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
