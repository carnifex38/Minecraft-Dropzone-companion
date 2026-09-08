package com.dorosz.dropzone.social;

import java.util.Optional;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.dorosz.dropzone.Dropzone;

public final class GiftCategoryResolver {
    private static final TagKey<Item> WEAPONS_TAG = tag("gift_weapons");
    private static final TagKey<Item> TOOLS_TAG = tag("gift_tools");
    private static final TagKey<Item> FLOWERS_TAG = tag("gift_flowers");
    private static final TagKey<Item> BOOKS_TAG = tag("gift_books");
    private static final TagKey<Item> SHINY_RARE_TAG = tag("gift_shiny_rare");

    private GiftCategoryResolver() {
    }

    public static Optional<GiftCategory> resolve(ItemStack stack) {
        if (stack.is(WEAPONS_TAG)) {
            return Optional.of(GiftCategory.WEAPONS);
        }
        if (stack.is(TOOLS_TAG)) {
            return Optional.of(GiftCategory.TOOLS);
        }
        if (stack.has(DataComponents.FOOD)) {
            return Optional.of(GiftCategory.FOOD);
        }
        if (stack.is(FLOWERS_TAG)) {
            return Optional.of(GiftCategory.FLOWERS);
        }
        if (stack.is(BOOKS_TAG)) {
            return Optional.of(GiftCategory.BOOKS);
        }
        if (stack.is(SHINY_RARE_TAG)) {
            return Optional.of(GiftCategory.SHINY_RARE);
        }
        return Optional.empty();
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, path));
    }
}
