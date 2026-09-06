package com.dorosz.dropzone.ai.cooking;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.worksite.KitchenGeometry;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

public final class CookPlanner {
    private CookPlanner() {}

    public record Plan(
            RecipeHolder<? extends AbstractCookingRecipe> recipe, RecipeType<?> stationType, Item ingredient, Item result, int resultCount, int cookTime, int items
    ) {}

    public record Fuel(Item item, int burnTicksPerUnit, int units, int itemsCovered) {}

    public static Optional<Plan> plan(
            CookingRecipes recipes, HolderLookup.Provider registries, Item target, Map<Item, Integer> available, int itemsWanted, int maxItems,
            RecipeType<?> stationType
    ) {
        Plan best = null;
        for (CookingRecipes.Option option : recipes.recipesFor(target, stationType)) {
            AbstractCookingRecipe recipe = option.holder().value();
            Item ingredient = pickIngredient(recipe.getIngredients().get(0), available);
            if (ingredient == null) {
                continue;
            }
            ItemStack result = recipe.getResultItem(registries);
            int resultCount = Math.max(1, result.getCount());
            int wantedCooks = ceilDiv(itemsWanted, resultCount);
            int items = Math.min(Math.min(maxItems, wantedCooks), available.getOrDefault(ingredient, 0));
            if (items <= 0) {
                continue;
            }
            if (best == null || items > best.items()) {
                best = new Plan(option.holder(), stationType, ingredient, result.getItem(), resultCount, recipe.getCookingTime(), items);
            }
        }
        return Optional.ofNullable(best);
    }

    public static Optional<Fuel> chooseFuel(
            Set<ResourceLocation> fuelList, Map<Item, Integer> available, RecipeType<?> stationType, boolean smoker, int items, int cookTime
    ) {
        Fuel best = null;
        for (ResourceLocation id : fuelList) {
            Item fuelItem = BuiltInRegistries.ITEM.get(id);
            int stock = available.getOrDefault(fuelItem, 0);
            if (fuelItem == Items.AIR || stock <= 0) {
                continue;
            }
            int burn = KitchenGeometry.burnTicksPerUnit(new ItemStack(fuelItem), stationType, smoker);
            if (burn <= 0) {
                continue;
            }
            int unitsNeeded = unitsFor(items, cookTime, burn);
            int units = Math.min(unitsNeeded, stock);
            int covered = Math.min(items, itemsCoveredBy(units, cookTime, burn));
            if (covered >= items) {
                return Optional.of(new Fuel(fuelItem, burn, units, covered));
            }
            if (best == null || covered > best.itemsCovered()) {
                best = new Fuel(fuelItem, burn, units, covered);
            }
        }
        return Optional.ofNullable(best);
    }

    public static int unitsFor(int items, int cookTime, int burnTicksPerUnit) {
        return burnTicksPerUnit <= 0 ? Integer.MAX_VALUE : ceilDiv(items * cookTime, burnTicksPerUnit);
    }

    public static int itemsCoveredBy(int units, int cookTime, int burnTicksPerUnit) {
        if (cookTime <= 0) {
            return Integer.MAX_VALUE;
        }
        long covered = (long) units * burnTicksPerUnit / cookTime;
        return (int) Math.min(Integer.MAX_VALUE, covered);
    }

    @Nullable
    private static Item pickIngredient(Ingredient ingredient, Map<Item, Integer> available) {
        Item best = null;
        int bestCount = 0;
        for (Map.Entry<Item, Integer> entry : available.entrySet()) {
            if (entry.getValue() > bestCount && ingredient.test(new ItemStack(entry.getKey()))) {
                best = entry.getKey();
                bestCount = entry.getValue();
            }
        }
        return best;
    }

    private static int ceilDiv(int value, int divisor) {
        return (value + divisor - 1) / divisor;
    }
}
