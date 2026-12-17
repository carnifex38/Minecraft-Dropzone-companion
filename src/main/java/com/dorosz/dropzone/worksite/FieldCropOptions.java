package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;

public final class FieldCropOptions {
    private FieldCropOptions() {}

    public record Option(ResourceLocation blockId, Block block, Item seed) {}

    public static List<Option> all(LevelReader level) {
        Map<Item, Block> blockBySeed = new LinkedHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof BlockItem placing && FieldCropKind.isSupported(placing.getBlock())) {
                blockBySeed.putIfAbsent(item, placing.getBlock());
            }
        }
        Map<Item, Block> fallbackBySeed = new LinkedHashMap<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!FieldCropKind.isSupported(block)) {
                continue;
            }
            Item seed = FieldCropKind.seedItem(block, level);
            if (seed == Items.AIR || blockBySeed.containsKey(seed)) {
                continue;
            }
            fallbackBySeed.merge(seed, block, (kept, candidate) -> closerMatch(seed, kept, candidate));
        }
        blockBySeed.putAll(fallbackBySeed);

        List<Option> options = new ArrayList<>(blockBySeed.size());
        blockBySeed.forEach((seed, block) -> options.add(new Option(BuiltInRegistries.BLOCK.getKey(block), block, seed)));
        return options;
    }

    private static Block closerMatch(Item seed, Block kept, Block candidate) {
        String seedNamespace = BuiltInRegistries.ITEM.getKey(seed).getNamespace();
        ResourceLocation keptId = BuiltInRegistries.BLOCK.getKey(kept);
        ResourceLocation candidateId = BuiltInRegistries.BLOCK.getKey(candidate);
        boolean keptSameMod = keptId.getNamespace().equals(seedNamespace);
        boolean candidateSameMod = candidateId.getNamespace().equals(seedNamespace);
        if (keptSameMod != candidateSameMod) {
            return keptSameMod ? kept : candidate;
        }
        if (keptId.getPath().length() != candidateId.getPath().length()) {
            return keptId.getPath().length() < candidateId.getPath().length() ? kept : candidate;
        }
        return keptId.compareTo(candidateId) <= 0 ? kept : candidate;
    }
}
