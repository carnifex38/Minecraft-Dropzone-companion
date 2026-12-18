package com.dorosz.dropzone.ai.mining;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class OreBlocks {
    private static final TagKey<Item> ORES_TAG = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ores"));

    private OreBlocks() {}

    public static boolean isOre(BlockState state) {
        if (state.isAir()) {
            return false;
        }
        Item item = state.getBlock().asItem();
        return item != Items.AIR && item.builtInRegistryHolder().is(ORES_TAG);
    }

    public static boolean belongToTheSameVein(Block first, Block second) {
        if (first == second) {
            return true;
        }
        ResourceLocation firstId = BuiltInRegistries.BLOCK.getKey(first);
        ResourceLocation secondId = BuiltInRegistries.BLOCK.getKey(second);
        return firstId.getNamespace().equals(secondId.getNamespace())
                && OreFamily.key(firstId.getPath()).equals(OreFamily.key(secondId.getPath()));
    }
}
