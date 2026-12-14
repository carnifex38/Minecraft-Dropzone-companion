package com.dorosz.dropzone.worksite;

import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public record FoodListEntry(ResourceLocation id, boolean tag) {
    public static final int MAX_ENTRIES = 64;
    public static final String DEFAULT_ENCODED = "#c:foods/food_poisoning,#c:foods/golden,#c:foods/raw_meat,#c:foods/raw_fish";

    private static final char TAG_PREFIX = '#';

    public static FoodListEntry ofItem(Item item) {
        return new FoodListEntry(BuiltInRegistries.ITEM.getKey(item), false);
    }

    public static FoodListEntry ofTag(ResourceLocation id) {
        return new FoodListEntry(id, true);
    }

    public boolean matches(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (this.tag) {
            return stack.is(TagKey.create(Registries.ITEM, this.id));
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(this.id);
    }

    public static boolean anyMatches(Set<FoodListEntry> entries, ItemStack stack) {
        for (FoodListEntry entry : entries) {
            if (entry.matches(stack)) {
                return true;
            }
        }
        return false;
    }

    public static String encode(Set<FoodListEntry> entries) {
        StringBuilder builder = new StringBuilder();
        for (FoodListEntry entry : entries) {
            if (builder.length() > 0) {
                builder.append(',');
            }
            if (entry.tag) {
                builder.append(TAG_PREFIX);
            }
            builder.append(entry.id);
        }
        return builder.toString();
    }

    public static Set<FoodListEntry> decode(String raw) {
        Set<FoodListEntry> entries = new LinkedHashSet<>();
        if (raw.isEmpty()) {
            return entries;
        }
        for (String part : raw.split(",")) {
            if (entries.size() >= MAX_ENTRIES) {
                break;
            }
            boolean tag = part.length() > 0 && part.charAt(0) == TAG_PREFIX;
            ResourceLocation id = ResourceLocation.tryParse(tag ? part.substring(1) : part);
            if (id != null && !id.getPath().isEmpty()) {
                entries.add(new FoodListEntry(id, tag));
            }
        }
        return entries;
    }

    public static Set<FoodListEntry> registeredOnly(Set<FoodListEntry> entries) {
        Set<FoodListEntry> accepted = new LinkedHashSet<>();
        for (FoodListEntry entry : entries) {
            if (entry.tag() || BuiltInRegistries.ITEM.containsKey(entry.id())) {
                accepted.add(entry);
            }
        }
        return accepted;
    }

    public static Set<FoodListEntry> defaults() {
        return decode(DEFAULT_ENCODED);
    }
}
