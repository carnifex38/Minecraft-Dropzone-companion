package com.dorosz.dropzone.social;

import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

public enum NotableBiome {
    DESERT("event.biome_desert_first"),
    TAIGA("event.biome_taiga_first"),
    JUNGLE("event.biome_jungle_first"),
    MUSHROOM("event.biome_mushroom_first"),
    DEEP_DARK("event.biome_deep_dark_adjacent");

    private final String triggerKey;

    NotableBiome(String triggerKey) {
        this.triggerKey = triggerKey;
    }

    public String triggerKey() {
        return this.triggerKey;
    }

    public static Optional<NotableBiome> fromBiome(Holder<Biome> biome) {
        if (biome.is(Biomes.DESERT)) {
            return Optional.of(DESERT);
        }
        if (biome.is(BiomeTags.IS_TAIGA)) {
            return Optional.of(TAIGA);
        }
        if (biome.is(BiomeTags.IS_JUNGLE)) {
            return Optional.of(JUNGLE);
        }
        if (biome.is(Biomes.MUSHROOM_FIELDS)) {
            return Optional.of(MUSHROOM);
        }
        if (biome.is(Biomes.DEEP_DARK)) {
            return Optional.of(DEEP_DARK);
        }
        return Optional.empty();
    }
}
