package com.dorosz.dropzone.worksite;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.crafting.CraftingRecipes;
import com.dorosz.dropzone.ai.furnace.FurnaceRecipeIndex;
import com.dorosz.dropzone.ai.furnace.FurnaceWorkProfile;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

public final class SiteAcceptance {
    private SiteAcceptance() {}

    private static final TagKey<Item> FARMING = tag("site_farming");
    private static final TagKey<Item> WOOD_CUTTING = tag("site_wood_cutting");
    private static final TagKey<Item> MINING = tag("site_mining");
    private static final TagKey<Item> QUARRY_OUTPUT = tag("site_mining_quarry");
    private static final TagKey<Item> FISHING = tag("site_fishing");
    private static final TagKey<Item> HUSBANDRY = tag("site_husbandry");

    public static boolean accepts(WorkSiteMarkerBlockEntity site, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (site.isStorehouse()) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return isStocked(site, id) || isWhatTheJobHandles(site, stack, id);
    }

    private static boolean isWhatTheJobHandles(WorkSiteMarkerBlockEntity site, ItemStack stack, ResourceLocation id) {
        WorkJob job = site.category();
        return switch (job) {
            case FARMING -> stack.is(FARMING) || isPlannedSeed(site, stack);
            case WOOD_CUTTING -> stack.is(WOOD_CUTTING);
            case MINING -> stack.is(MINING) || (site.miningTask() == WorkSiteJobType.QUARRY && stack.is(QUARRY_OUTPUT));
            case FISHING -> stack.is(FISHING);
            case HUSBANDRY -> stack.is(HUSBANDRY);
            case CRAFTING -> isBillItem(site, id) || isBillIngredient(site, stack) || isCraftable(site, stack) || LeftoverContainers.ITEMS.contains(stack.getItem());
            case SMELTING -> isBillItem(site, id) || isBillIngredient(site, stack) || isProducedBy(site, FurnaceWorkProfile.SMELTING, stack)
                    || isStationFuelOrLeftover(site, stack, id);
            case COOKING -> isBillItem(site, id) || isBillIngredient(site, stack) || isProducedBy(site, FurnaceWorkProfile.COOKING, stack)
                    || isStationFuelOrLeftover(site, stack, id);
            case COURIER -> false;
        };
    }

    private static boolean isStocked(WorkSiteMarkerBlockEntity site, ResourceLocation id) {
        for (CraftingBill rule : site.stockRules()) {
            if (rule.item().equals(id)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBillItem(WorkSiteMarkerBlockEntity site, ResourceLocation id) {
        for (CraftingBill bill : site.craftingBills()) {
            if (bill.item().equals(id)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBillIngredient(WorkSiteMarkerBlockEntity site, ItemStack stack) {
        Level level = site.getLevel();
        if (level == null || site.craftingBills().isEmpty()) {
            return false;
        }
        FurnaceWorkProfile profile = FurnaceWorkProfile.forJob(site.category());
        for (CraftingBill bill : site.craftingBills()) {
            Item product = BuiltInRegistries.ITEM.get(bill.item());
            boolean craftedHere = profile == null || profile.craftsAtTable(level, product);
            if (craftedHere && anyRecipeConsumes(CraftingRecipes.of(level).recipesFor(product), stack)) {
                return true;
            }
            if (profile != null) {
                for (FurnaceRecipeIndex.Option option : FurnaceRecipeIndex.of(level, profile).recipesFor(product)) {
                    if (consumes(option.holder().value(), stack)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean anyRecipeConsumes(List<? extends RecipeHolder<? extends Recipe<?>>> recipes, ItemStack stack) {
        for (RecipeHolder<? extends Recipe<?>> holder : recipes) {
            if (consumes(holder.value(), stack)) {
                return true;
            }
        }
        return false;
    }

    private static boolean consumes(Recipe<?> recipe, ItemStack stack) {
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (!ingredient.isEmpty() && ingredient.test(stack)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCraftable(WorkSiteMarkerBlockEntity site, ItemStack stack) {
        Level level = site.getLevel();
        return level != null && CraftingRecipes.of(level).isCraftable(stack.getItem());
    }

    private static boolean isProducedBy(WorkSiteMarkerBlockEntity site, FurnaceWorkProfile profile, ItemStack stack) {
        Level level = site.getLevel();
        return level != null && profile.isProducible(level, stack.getItem());
    }

    private static boolean isStationFuelOrLeftover(WorkSiteMarkerBlockEntity site, ItemStack stack, ResourceLocation id) {
        return site.stationFuel().contains(id) || LeftoverContainers.ITEMS.contains(stack.getItem());
    }

    private static final class LeftoverContainers {
        static final Set<Item> ITEMS = collect();

        private static Set<Item> collect() {
            Set<Item> leftovers = new HashSet<>();
            for (Item item : BuiltInRegistries.ITEM) {
                Item remainder = item.getCraftingRemainingItem();
                if (remainder != null) {
                    leftovers.add(remainder);
                }
            }
            return Set.copyOf(leftovers);
        }
    }

    private static boolean isPlannedSeed(WorkSiteMarkerBlockEntity site, ItemStack stack) {
        Level level = site.getLevel();
        return level != null && site.plannedSeedItems(level).contains(stack.getItem());
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, path));
    }
}
