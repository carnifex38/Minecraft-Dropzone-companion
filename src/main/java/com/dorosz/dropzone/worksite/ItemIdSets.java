package com.dorosz.dropzone.worksite;

import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.resources.ResourceLocation;

public final class ItemIdSets {
    private ItemIdSets() {}

    public static String encode(Set<ResourceLocation> items) {
        StringBuilder builder = new StringBuilder();
        boolean first = true;
        for (ResourceLocation item : items) {
            if (!first) {
                builder.append(',');
            }
            builder.append(item);
            first = false;
        }
        return builder.toString();
    }

    public static Set<ResourceLocation> decode(String raw) {
        Set<ResourceLocation> items = new LinkedHashSet<>();
        if (raw.isEmpty()) {
            return items;
        }
        for (String entry : raw.split(",")) {
            try {
                items.add(ResourceLocation.parse(entry));
            } catch (RuntimeException ignored) {
            }
        }
        return items;
    }
}
