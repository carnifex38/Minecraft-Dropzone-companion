package com.dorosz.dropzone.ai.courier;

import java.util.HashSet;
import java.util.Set;

import com.dorosz.dropzone.worksite.CraftingBill;
import com.dorosz.dropzone.ai.crafting.CraftingRecipes;
import com.dorosz.dropzone.ai.furnace.FurnaceRecipeIndex;
import com.dorosz.dropzone.ai.furnace.FurnaceWorkProfile;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

public final class SiteWorkingMaterials {
    private SiteWorkingMaterials() {}

    private static final Item[] PEN_TOOLS = {Items.BUCKET, Items.SHEARS};
    private static final Set<Item> PEN_FEED = Set.of(Items.WHEAT, Items.CARROT, Items.WHEAT_SEEDS);

    public static Set<Item> keptByTheStack(ServerLevel level, WorkSiteMarkerBlockEntity site) {
        return site.category() == WorkJob.HUSBANDRY ? PEN_FEED : FieldSeedReserve.plannedSeeds(level, site);
    }

    public static Set<ResourceLocation> of(ServerLevel level, WorkSiteMarkerBlockEntity site) {
        Set<ResourceLocation> materials = new HashSet<>();
        WorkJob job = site.category();
        if (job == WorkJob.HUSBANDRY) {
            for (Item supply : PEN_TOOLS) {
                materials.add(BuiltInRegistries.ITEM.getKey(supply));
            }
            return materials;
        }
        FurnaceWorkProfile furnaceProfile = FurnaceWorkProfile.forJob(job);
        if (job != WorkJob.CRAFTING && furnaceProfile == null) {
            return materials;
        }
        boolean usesTheTable = job == WorkJob.CRAFTING || furnaceProfile.usesCraftingTable();
        for (CraftingBill bill : site.craftingBills()) {
            Item product = BuiltInRegistries.ITEM.get(bill.item());
            if (product == Items.AIR) {
                continue;
            }
            if (usesTheTable) {
                CraftingRecipes.of(level).recipesFor(product).forEach(holder -> addIngredients(materials, holder.value()));
            }
            if (furnaceProfile != null) {
                FurnaceRecipeIndex.of(level, furnaceProfile).recipesFor(product).forEach(option -> addIngredients(materials, option.holder().value()));
            }
        }
        if (furnaceProfile != null && !site.craftingBills().isEmpty()) {
            materials.addAll(site.stationFuel());
        }
        return materials;
    }

    private static void addIngredients(Set<ResourceLocation> materials, Recipe<?> recipe) {
        for (Ingredient ingredient : recipe.getIngredients()) {
            for (ItemStack choice : ingredient.getItems()) {
                materials.add(BuiltInRegistries.ITEM.getKey(choice.getItem()));
            }
        }
    }
}
