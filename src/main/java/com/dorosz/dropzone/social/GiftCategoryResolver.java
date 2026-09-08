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
    private static final TagKey<Item> ROTTEN_FOOD_TAG = tag("gift_rotten_food");
    private static final TagKey<Item> CURRENCY_TAG = tag("gift_currency");
    private static final TagKey<Item> GOLDEN_FOOD_TAG = tag("gift_golden_food");

    private GiftCategoryResolver() {
    }

    public static Optional<GiftCategory> resolve(ItemStack stack) {
        if (stack.is(ROTTEN_FOOD_TAG)) {
            return Optional.of(GiftCategory.ROTTEN_FOOD);
        }
        if (stack.is(CURRENCY_TAG)) {
            return Optional.of(GiftCategory.CURRENCY);
        }
        if (stack.has(DataComponents.FOOD)) {
            return Optional.of(GiftCategory.FOOD);
        }
        return Optional.empty();
    }

    public static boolean isGoldenFood(ItemStack stack) {
        return stack.is(GOLDEN_FOOD_TAG);
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, path));
    }
}
