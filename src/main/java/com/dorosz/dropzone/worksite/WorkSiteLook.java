package com.dorosz.dropzone.worksite;

import java.util.Locale;

import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.util.StringRepresentable;

public enum WorkSiteLook implements StringRepresentable {
    MINING,
    WOOD_CUTTING,
    FARMING,
    HUSBANDRY,
    FISHING,
    CRAFTING,
    COOKING,
    SMELTING,
    STOREHOUSE;

    private final String serializedName = this.name().toLowerCase(Locale.ROOT);

    public static WorkSiteLook of(WorkSiteKind kind, WorkJob category) {
        if (kind == WorkSiteKind.STOREHOUSE) {
            return STOREHOUSE;
        }
        return switch (category) {
            case WOOD_CUTTING -> WOOD_CUTTING;
            case FARMING -> FARMING;
            case HUSBANDRY -> HUSBANDRY;
            case FISHING -> FISHING;
            case CRAFTING -> CRAFTING;
            case COOKING -> COOKING;
            case SMELTING -> SMELTING;
            case MINING, COURIER -> MINING;
        };
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }
}
