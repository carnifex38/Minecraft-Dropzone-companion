package com.dorosz.dropzone.social;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import com.dorosz.dropzone.Dropzone;

public final class GiftRewardPool {
    private static final List<TagKey<Item>> POOLS = List.of(tag("gift_tools"), tag("gift_weapons"), tag("gift_armor"));

    private GiftRewardPool() {
    }

    public static Optional<Item> randomRewardItem(RandomSource random) {
        TagKey<Item> pool = POOLS.get(random.nextInt(POOLS.size()));
        List<Item> candidates = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR && item.builtInRegistryHolder().is(pool)) {
                candidates.add(item);
            }
        }
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(candidates.get(random.nextInt(candidates.size())));
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, path));
    }
}
