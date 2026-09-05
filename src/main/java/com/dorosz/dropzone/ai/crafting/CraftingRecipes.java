package com.dorosz.dropzone.ai.crafting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.HolderLookup;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class CraftingRecipes {
    private static final Map<RecipeManager, CraftingRecipes> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

    private final Map<Item, List<RecipeHolder<CraftingRecipe>>> byResult;

    private CraftingRecipes(Map<Item, List<RecipeHolder<CraftingRecipe>>> byResult) {
        this.byResult = byResult;
    }

    public static CraftingRecipes of(Level level) {
        RecipeManager manager = level.getRecipeManager();
        CraftingRecipes cached = CACHE.get(manager);
        if (cached == null) {
            cached = index(manager, level.registryAccess());
            CACHE.put(manager, cached);
        }
        return cached;
    }

    public static void invalidate(RecipeManager manager) {
        CACHE.remove(manager);
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener((ResourceManagerReloadListener) resourceManager -> CACHE.clear());
    }

    public static CraftingRecipes index(RecipeManager manager, HolderLookup.Provider registries) {
        Map<Item, List<RecipeHolder<CraftingRecipe>>> byResult = new HashMap<>();
        for (RecipeHolder<CraftingRecipe> holder : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
            CraftingRecipe recipe = holder.value();
            if (recipe.isSpecial()) {
                continue;
            }
            ItemStack result = recipe.getResultItem(registries);
            if (result.isEmpty()) {
                continue;
            }
            byResult.computeIfAbsent(result.getItem(), item -> new ArrayList<>()).add(holder);
        }
        return new CraftingRecipes(byResult);
    }

    public Set<Item> craftableItems() {
        return this.byResult.keySet();
    }

    public boolean isCraftable(Item item) {
        return this.byResult.containsKey(item);
    }

    public List<RecipeHolder<CraftingRecipe>> recipesFor(Item item) {
        return this.byResult.getOrDefault(item, List.of());
    }
}
