package com.dorosz.dropzone.social;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class RankedGiftFoods {
    public static final TagKey<Item> TAG =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "gift_ranked_foods"));

    private RankedGiftFoods() {}

    public static List<Item> inAFixedOrder() {
        List<Item> foods = new ArrayList<>();
        for (Holder<Item> food : BuiltInRegistries.ITEM.getTagOrEmpty(TAG)) {
            foods.add(food.value());
        }
        foods.sort(Comparator.comparing(food -> BuiltInRegistries.ITEM.getKey(food).toString()));
        return foods;
    }

    public static FoodTastes<Item> tastesOf(UUID companionId, GiftAffinity personalityFeelingAboutFood) {
        return FoodTastes.pickedFor(companionId, inAFixedOrder(), FoodTastes.likedFoodsFor(personalityFeelingAboutFood));
    }
}
