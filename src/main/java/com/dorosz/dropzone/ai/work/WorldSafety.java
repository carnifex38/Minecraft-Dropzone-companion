package com.dorosz.dropzone.ai.work;

import java.util.List;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;

public final class WorldSafety {
    private WorldSafety() {}

    private static final List<TagKey<Item>> REFINED_BLOCK_TAGS = List.of(
            ItemTags.PLANKS,
            ItemTags.WOOL,
            ItemTags.TERRACOTTA,
            ItemTags.STAIRS,
            ItemTags.SLABS,
            ItemTags.WALLS,
            forgeTag("bricks"),
            forgeTag("concretes"),
            forgeTag("glass_blocks"),
            forgeTag("glass_panes")
    );

    public static boolean isWithinHomeSafeZone(CompanionEntity companion, BlockPos pos) {
        return companion.getHomePos()
                .map(homePos -> homePos.distSqr(pos) <= (double) companion.getHomeRadius() * companion.getHomeRadius())
                .orElse(false);
    }

    public static boolean isRefinedBlock(BlockState state) {
        Item item = state.getBlock().asItem();
        if (item.builtInRegistryHolder().isBound()) {
            for (TagKey<Item> tag : REFINED_BLOCK_TAGS) {
                if (item.builtInRegistryHolder().is(tag)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static TagKey<Item> forgeTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }
}
