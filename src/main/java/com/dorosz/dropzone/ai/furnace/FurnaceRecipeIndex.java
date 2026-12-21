package com.dorosz.dropzone.ai.furnace;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.worksite.StationKind;

import net.minecraft.core.HolderLookup;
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
public final class FurnaceRecipeIndex {
    private static final Map<RecipeManager, Map<WorkJob, FurnaceRecipeIndex>> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

    public record Option(RecipeHolder<? extends AbstractCookingRecipe> holder, RecipeType<?> stationType) {}

    private final Map<Item, List<Option>> byResult;

    private FurnaceRecipeIndex(Map<Item, List<Option>> byResult) {
        this.byResult = byResult;
    }

    public static FurnaceRecipeIndex of(Level level, FurnaceWorkProfile profile) {
        RecipeManager manager = level.getRecipeManager();
        Map<WorkJob, FurnaceRecipeIndex> perJob;
        synchronized (CACHE) {
            perJob = CACHE.computeIfAbsent(manager, ignored -> Collections.synchronizedMap(new EnumMap<>(WorkJob.class)));
        }
        FurnaceRecipeIndex cached = perJob.get(profile.job());
        if (cached == null) {
            cached = index(manager, level.registryAccess(), profile);
            perJob.put(profile.job(), cached);
        }
        return cached;
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener((ResourceManagerReloadListener) resourceManager -> CACHE.clear());
    }

    public static FurnaceRecipeIndex index(RecipeManager manager, HolderLookup.Provider registries, FurnaceWorkProfile profile) {
        Map<Item, List<Option>> byResult = new HashMap<>();
        for (StationKind kind : profile.stations()) {
            indexType(manager, registries, kind.recipeType(), profile, byResult);
        }
        return new FurnaceRecipeIndex(byResult);
    }

    @SuppressWarnings("unchecked")
    private static void indexType(
            RecipeManager manager, HolderLookup.Provider registries, RecipeType<?> type, FurnaceWorkProfile profile, Map<Item, List<Option>> byResult
    ) {
        for (RecipeHolder<? extends AbstractCookingRecipe> holder : manager.getAllRecipesFor((RecipeType<AbstractCookingRecipe>) type)) {
            ItemStack result = holder.value().getResultItem(registries);
            if (!profile.accepts(result) || holder.value().getIngredients().isEmpty()) {
                continue;
            }
            byResult.computeIfAbsent(result.getItem(), item -> new ArrayList<>()).add(new Option(holder, type));
        }
    }

    public Set<Item> producibleItems() {
        return this.byResult.keySet();
    }

    public boolean isProducible(Item item) {
        return this.byResult.containsKey(item);
    }

    public List<Option> recipesFor(Item item) {
        return this.byResult.getOrDefault(item, List.of());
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
