package com.dorosz.dropzone.ai.crafting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;

public final class CraftPlanner {
    private CraftPlanner() {}

    private static final int GRID_WIDTH = 3;

    public record Plan(RecipeHolder<CraftingRecipe> recipe, int resultCount, Map<Item, Integer> perCraft, int crafts) {}

    public record Layout(int width, int height, List<ItemStack> items) {}

    public static Optional<Plan> plan(
            CraftingRecipes recipes, HolderLookup.Provider registries, Item target, Map<Item, Integer> available, int itemsWanted, int maxCrafts
    ) {
        Plan best = null;
        for (RecipeHolder<CraftingRecipe> holder : recipes.recipesFor(target)) {
            CraftingRecipe recipe = holder.value();
            int resultCount = Math.max(1, recipe.getResultItem(registries).getCount());
            Map<Item, Integer> perCraft = assignIngredients(recipe.getIngredients(), available);
            if (perCraft == null) {
                continue;
            }
            int wantedCrafts = ceilDiv(itemsWanted, resultCount);
            int crafts = Math.min(Math.min(maxCrafts, wantedCrafts), maxCraftsFor(perCraft, available));
            if (crafts <= 0) {
                continue;
            }
            if (best == null || crafts > best.crafts()) {
                best = new Plan(holder, resultCount, perCraft, crafts);
            }
        }
        return Optional.ofNullable(best);
    }

    public static int maxCraftsFor(Map<Item, Integer> perCraft, Map<Item, Integer> available) {
        int crafts = Integer.MAX_VALUE;
        for (Map.Entry<Item, Integer> need : perCraft.entrySet()) {
            crafts = Math.min(crafts, available.getOrDefault(need.getKey(), 0) / need.getValue());
        }
        return perCraft.isEmpty() ? 0 : crafts;
    }

    @Nullable
    public static Layout layout(CraftingRecipe recipe, Map<Item, Integer> available) {
        List<Ingredient> ingredients = recipe.getIngredients();
        int width;
        int height;
        if (recipe instanceof ShapedRecipe shaped) {
            width = shaped.getWidth();
            height = shaped.getHeight();
        } else {
            width = Math.min(GRID_WIDTH, Math.max(1, ingredients.size()));
            height = ceilDiv(ingredients.size(), GRID_WIDTH);
        }
        Item[] picks = pickAll(ingredients, available);
        if (picks == null) {
            return null;
        }
        List<ItemStack> items = new ArrayList<>(width * height);
        for (Item pick : picks) {
            items.add(pick == null ? ItemStack.EMPTY : new ItemStack(pick));
        }
        while (items.size() < width * height) {
            items.add(ItemStack.EMPTY);
        }
        return new Layout(width, height, items);
    }

    @Nullable
    private static Map<Item, Integer> assignIngredients(List<Ingredient> ingredients, Map<Item, Integer> available) {
        Item[] picks = pickAll(ingredients, available);
        if (picks == null) {
            return null;
        }
        Map<Item, Integer> perCraft = new LinkedHashMap<>();
        for (Item pick : picks) {
            if (pick != null) {
                perCraft.merge(pick, 1, Integer::sum);
            }
        }
        return perCraft.isEmpty() ? null : perCraft;
    }

    @Nullable
    private static Item[] pickAll(List<Ingredient> ingredients, Map<Item, Integer> available) {
        IngredientMatcher[] matchers = new IngredientMatcher[ingredients.size()];
        List<Integer> slotsNarrowestFirst = new ArrayList<>();
        for (int slot = 0; slot < ingredients.size(); slot++) {
            Ingredient ingredient = ingredients.get(slot);
            if (!ingredient.isEmpty()) {
                matchers[slot] = IngredientMatcher.of(ingredient);
                slotsNarrowestFirst.add(slot);
            }
        }
        slotsNarrowestFirst.sort(Comparator.comparingInt(slot -> candidateCount(matchers[slot], available)));
        Map<Item, Integer> remaining = new HashMap<>(available);
        Item[] picks = new Item[ingredients.size()];
        for (int slot : slotsNarrowestFirst) {
            Item pick = pickFor(matchers[slot], remaining);
            if (pick == null) {
                return null;
            }
            remaining.merge(pick, -1, Integer::sum);
            picks[slot] = pick;
        }
        return picks;
    }

    private static int candidateCount(IngredientMatcher matcher, Map<Item, Integer> available) {
        int candidates = 0;
        for (Map.Entry<Item, Integer> entry : available.entrySet()) {
            if (entry.getValue() > 0 && matcher.accepts(entry.getKey())) {
                candidates++;
            }
        }
        return candidates;
    }

    @Nullable
    private static Item pickFor(IngredientMatcher matcher, Map<Item, Integer> remaining) {
        Item best = null;
        int bestCount = 0;
        for (Map.Entry<Item, Integer> entry : remaining.entrySet()) {
            int count = entry.getValue();
            if (count <= 0 || count <= bestCount) {
                continue;
            }
            if (matcher.accepts(entry.getKey())) {
                best = entry.getKey();
                bestCount = count;
            }
        }
        return best;
    }

    private record IngredientMatcher(Ingredient ingredient, @Nullable Set<Item> acceptedItems) {
        static IngredientMatcher of(Ingredient ingredient) {
            if (ingredient.isCustom() && !ingredient.getCustomIngredient().isSimple()) {
                return new IngredientMatcher(ingredient, null);
            }
            Set<Item> accepted = new HashSet<>();
            for (ItemStack stack : ingredient.getItems()) {
                accepted.add(stack.getItem());
            }
            return new IngredientMatcher(ingredient, accepted);
        }

        boolean accepts(Item item) {
            return this.acceptedItems != null ? this.acceptedItems.contains(item) : this.ingredient.test(new ItemStack(item));
        }
    }

    private static int ceilDiv(int value, int divisor) {
        return (value + divisor - 1) / divisor;
    }
}
