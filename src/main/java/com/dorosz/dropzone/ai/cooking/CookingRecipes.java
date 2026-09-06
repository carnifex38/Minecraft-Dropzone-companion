package com.dorosz.dropzone.ai.cooking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class CookingRecipes {
    private static final Map<RecipeManager, CookingRecipes> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

    public record Option(RecipeHolder<? extends AbstractCookingRecipe> holder, RecipeType<?> stationType) {}

    private final Map<Item, List<Option>> byResult;

    private CookingRecipes(Map<Item, List<Option>> byResult) {
        this.byResult = byResult;
    }

    public static CookingRecipes of(Level level) {
        RecipeManager manager = level.getRecipeManager();
        CookingRecipes cached = CACHE.get(manager);
        if (cached == null) {
            cached = index(manager, level.registryAccess());
            CACHE.put(manager, cached);
        }
        return cached;
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener((ResourceManagerReloadListener) resourceManager -> CACHE.clear());
    }

    public static CookingRecipes index(RecipeManager manager, HolderLookup.Provider registries) {
        Map<Item, List<Option>> byResult = new HashMap<>();
        indexType(manager, registries, RecipeType.SMOKING, byResult);
        indexType(manager, registries, RecipeType.SMELTING, byResult);
        return new CookingRecipes(byResult);
    }

    private static <T extends AbstractCookingRecipe> void indexType(
            RecipeManager manager, HolderLookup.Provider registries, RecipeType<T> type, Map<Item, List<Option>> byResult
    ) {
        for (RecipeHolder<T> holder : manager.getAllRecipesFor(type)) {
            ItemStack result = holder.value().getResultItem(registries);
            if (result.isEmpty() || !result.has(DataComponents.FOOD) || holder.value().getIngredients().isEmpty()) {
                continue;
            }
            byResult.computeIfAbsent(result.getItem(), item -> new ArrayList<>()).add(new Option(holder, type));
        }
    }

    public Set<Item> cookableItems() {
        return this.byResult.keySet();
    }

    public boolean isCookable(Item item) {
        return this.byResult.containsKey(item);
    }

    public List<Option> recipesFor(Item item, RecipeType<?> stationType) {
        List<Option> matching = new ArrayList<>();
        for (Option option : this.byResult.getOrDefault(item, List.of())) {
            if (option.stationType() == stationType) {
                matching.add(option);
            }
        }
        return matching;
    }
}
