package com.dorosz.dropzone.growth;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class KeepsakeItem extends Item {
    public KeepsakeItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(this.getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.dropzone.keepsake.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
