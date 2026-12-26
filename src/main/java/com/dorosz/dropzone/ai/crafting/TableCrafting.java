package com.dorosz.dropzone.ai.crafting;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.AssignedStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class TableCrafting {
    private TableCrafting() {}

    public static final int MAX_CRAFTS_PER_BATCH = 16;
    public static final int CRAFT_INTERVAL_TICKS = 30;

    public static Map<Item, Integer> missingMaterials(Map<Item, Integer> perCraft, int crafts, Map<Item, Integer> cargoCounts) {
        Map<Item, Integer> missing = new HashMap<>();
        perCraft.forEach((item, perOne) -> {
            int shortfall = perOne * crafts - cargoCounts.getOrDefault(item, 0);
            if (shortfall > 0) {
                missing.put(item, shortfall);
            }
        });
        return missing;
    }

    public static void withdrawMaterials(CompanionEntity companion, Container chest, Map<Item, Integer> perCraft, int crafts) {
        Map<Item, Integer> cargo = AssignedStorage.cargoMaterialCounts(companion);
        for (Map.Entry<Item, Integer> need : perCraft.entrySet()) {
            int wanted = need.getValue() * crafts - cargo.getOrDefault(need.getKey(), 0);
            if (wanted <= 0) {
                continue;
            }
            ItemStack extracted = AssignedStorage.extractMaterial(chest, need.getKey(), wanted);
            if (extracted.isEmpty()) {
                continue;
            }
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, extracted);
            if (!remainder.isEmpty()) {
                AssignedStorage.insert(chest, remainder);
            }
        }
    }

    public static boolean craftOnce(CompanionEntity companion, ServerLevel level, @Nullable ResourceLocation recipeId, String logPrefix) {
        if (recipeId == null) {
            return false;
        }
        Optional<RecipeHolder<?>> holder = level.getRecipeManager().byKey(recipeId);
        if (holder.isEmpty() || !(holder.get().value() instanceof CraftingRecipe recipe)) {
            return false;
        }
        CraftPlanner.Layout layout = CraftPlanner.layout(recipe, AssignedStorage.cargoMaterialCounts(companion));
        if (layout == null) {
            return false;
        }
        CraftingInput input = CraftingInput.of(layout.width(), layout.height(), layout.items());
        if (!recipe.matches(input, level)) {
            Dropzone.LOGGER.info("{} {} laid out {} for {} but the recipe rejected it", logPrefix, companion.getUUID(), layout.items(), recipeId);
            return false;
        }
        ItemStack result = recipe.assemble(input, level.registryAccess());
        if (result.isEmpty()) {
            return false;
        }
        NonNullList<ItemStack> leftovers = recipe.getRemainingItems(input);
        for (ItemStack used : layout.items()) {
            if (!used.isEmpty() && AssignedStorage.extractMaterialFromCargo(companion, used.getItem(), 1).isEmpty()) {
                return false;
            }
        }
        deliverToCargo(companion, level, result);
        for (ItemStack leftover : leftovers) {
            if (!leftover.isEmpty()) {
                deliverToCargo(companion, level, leftover);
            }
        }
        return true;
    }

    public static boolean isCraftingTable(ServerLevel level, BlockPos pos) {
        return level.isAreaLoaded(pos, 0) && level.getBlockState(pos).is(Blocks.CRAFTING_TABLE);
    }

    private static void deliverToCargo(CompanionEntity companion, ServerLevel level, ItemStack stack) {
        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, stack);
        if (!remainder.isEmpty()) {
            Block.popResource(level, companion.blockPosition(), remainder);
        }
    }
}
