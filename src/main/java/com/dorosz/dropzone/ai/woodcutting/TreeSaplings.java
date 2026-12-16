package com.dorosz.dropzone.ai.woodcutting;

import java.util.Optional;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SaplingBlock;

public final class TreeSaplings {
    private TreeSaplings() {}

    public static Optional<Block> saplingFor(Block trunk) {
        ResourceLocation trunkId = BuiltInRegistries.BLOCK.getKey(trunk);
        return SaplingNames.saplingPathFor(trunkId.getPath())
                .map(path -> ResourceLocation.fromNamespaceAndPath(trunkId.getNamespace(), path))
                .flatMap(id -> BuiltInRegistries.BLOCK.getOptional(id))
                .filter(TreeSaplings::isReplantable);
    }

    public static boolean isReplantable(Block block) {
        if (!SaplingNames.namesASapling(BuiltInRegistries.BLOCK.getKey(block).getPath()) || block.asItem() == Items.AIR) {
            return false;
        }
        return block instanceof SaplingBlock || block.defaultBlockState().is(BlockTags.SAPLINGS);
    }

    public static boolean isReplantableSapling(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && isReplantable(item.getBlock());
    }
}
