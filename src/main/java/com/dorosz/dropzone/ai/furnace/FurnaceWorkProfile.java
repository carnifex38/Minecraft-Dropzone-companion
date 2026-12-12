package com.dorosz.dropzone.ai.furnace;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.crafting.CraftingRecipes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.worksite.StationKind;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public record FurnaceWorkProfile(
        WorkJob job, String logTag, String siteName, int maxItemsPerBatch, List<StationKind> stations, boolean usesCraftingTable,
        Predicate<ItemStack> resultFilter
) {
    private static final TagKey<Item> KITCHEN_EXTRA_FOOD = TagKey.create(
            Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "kitchen_extra_food")
    );

    public static final FurnaceWorkProfile COOKING = new FurnaceWorkProfile(
            WorkJob.COOKING, "dropzone-cooking", "kitchen", 16, List.of(StationKind.SMOKER, StationKind.FURNACE), true,
            FurnaceWorkProfile::isKitchenFood
    );
    public static final FurnaceWorkProfile SMELTING = new FurnaceWorkProfile(
            WorkJob.SMELTING, "dropzone-smelting", "smelter", 64, List.of(StationKind.BLAST_FURNACE, StationKind.FURNACE), false,
            stack -> !isKitchenFood(stack)
    );

    private static final List<FurnaceWorkProfile> ALL = List.of(COOKING, SMELTING);

    @Nullable
    public static FurnaceWorkProfile forJob(@Nullable WorkJob job) {
        for (FurnaceWorkProfile profile : ALL) {
            if (profile.job() == job) {
                return profile;
            }
        }
        return null;
    }

    public static boolean isFurnaceJob(@Nullable WorkJob job) {
        return forJob(job) != null;
    }

    public static boolean isKitchenFood(ItemStack stack) {
        return stack.has(DataComponents.FOOD) || stack.is(KITCHEN_EXTRA_FOOD);
    }

    public boolean accepts(ItemStack result) {
        return !result.isEmpty() && this.resultFilter.test(result);
    }

    public boolean craftsAtTable(Level level, Item item) {
        return this.usesCraftingTable && this.accepts(item.getDefaultInstance()) && CraftingRecipes.of(level).isCraftable(item);
    }

    public boolean isProducible(Level level, Item item) {
        return FurnaceRecipeIndex.of(level, this).isProducible(item) || this.craftsAtTable(level, item);
    }

    public Set<Item> producibleItems(Level level) {
        Set<Item> items = new LinkedHashSet<>(FurnaceRecipeIndex.of(level, this).producibleItems());
        if (this.usesCraftingTable) {
            for (Item item : CraftingRecipes.of(level).craftableItems()) {
                if (this.accepts(item.getDefaultInstance())) {
                    items.add(item);
                }
            }
        }
        return items;
    }
}
