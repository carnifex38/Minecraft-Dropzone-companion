package com.dorosz.dropzone.ai.food;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.CompanionSleep;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.worksite.FoodListEntry;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public final class FoodRestock {
    private FoodRestock() {}

    public static int foodHeld(CompanionEntity companion) {
        int held = 0;
        for (int slot = 0; slot < CompanionEntity.HOTBAR_SIZE; slot++) {
            ItemStack stack = companion.getInventory().getItem(slot);
            if (FoodRules.isSafeToEat(companion, stack)) {
                held += stack.getCount();
            }
        }
        return held;
    }

    public static boolean isHomeAndFree(CompanionEntity companion) {
        return companion.getMode() == CompanionMode.HOME
                && companion.getHomePos().isPresent()
                && !companion.isSleeping()
                && companion.getTarget() == null
                && !CompanionSleep.isBedtime(companion);
    }

    public static boolean isBelowRestockLevel(CompanionEntity companion) {
        int target = companion.getFoodAtHand().items();
        return target > 0 && foodHeld(companion) * 2 < target;
    }

    public static boolean hasHotbarRoom(CompanionEntity companion) {
        for (int slot = 0; slot < CompanionEntity.HOTBAR_SIZE; slot++) {
            ItemStack stack = companion.getInventory().getItem(slot);
            if (stack.isEmpty()) {
                return true;
            }
            if (FoodRules.isSafeToEat(companion, stack) && stack.getCount() < stack.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    public static boolean wantsRestock(CompanionEntity companion) {
        return isHomeAndFree(companion) && isBelowRestockLevel(companion) && hasHotbarRoom(companion);
    }

    public static boolean kitchenCouldFeed(CompanionEntity companion) {
        return companion.level() instanceof ServerLevel level
                && companion.getFoodAtHand().items() > 0
                && hasHotbarRoom(companion)
                && findFoodChest(companion, level).isPresent();
    }

    public record FoodChest(BlockPos pos, Set<FoodListEntry> keptFood) {}

    public static Optional<FoodChest> beginRoute(CompanionEntity companion, ServerLevel level, ChestVisit visit) {
        Optional<FoodChest> chest = findFoodChest(companion, level);
        chest.ifPresent(found -> visit.beginRoute(List.of(found.pos())));
        return chest;
    }

    public static Optional<FoodChest> findFoodChest(CompanionEntity companion, ServerLevel level) {
        long now = level.getGameTime();
        for (WorkSiteMarkerBlockEntity kitchen : StorageNetwork.ownedSitesNear(companion, level, FoodRestock::isKitchen)) {
            for (BlockPos pos : kitchen.siteContainerPositions(level, now)) {
                Optional<Container> container = AssignedStorage.resolveContainerAt(level, pos);
                if (container.isPresent() && !takeableCounts(companion, container.get(), kitchen.keptFood()).isEmpty()) {
                    return Optional.of(new FoodChest(pos, kitchen.keptFood()));
                }
            }
        }
        return Optional.empty();
    }

    private static boolean isKitchen(WorkSiteMarkerBlockEntity site) {
        return !site.isStorehouse() && site.category() == WorkJob.COOKING;
    }

    public static void withdraw(CompanionEntity companion, Container chest, Set<FoodListEntry> keptFood) {
        int wanted = companion.getFoodAtHand().items() - foodHeld(companion);
        if (wanted <= 0) {
            return;
        }
        Map<Item, Integer> counts = takeableCounts(companion, chest, keptFood);
        Item chosen = null;
        int chosenCount = 0;
        for (Map.Entry<Item, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > chosenCount) {
                chosen = entry.getKey();
                chosenCount = entry.getValue();
            }
        }
        if (chosen == null) {
            return;
        }
        int remaining = wanted;
        for (int slot = 0; slot < chest.getContainerSize() && remaining > 0; slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.isEmpty() || !stack.is(chosen) || !FoodRules.mayBeTakenFromAKitchen(companion, stack, keptFood)) {
                continue;
            }
            ItemStack taken = chest.removeItem(slot, Math.min(remaining, stack.getCount()));
            chest.setChanged();
            ItemStack leftover = AssignedStorage.insert(companion.getInventory(), taken, 0, CompanionEntity.HOTBAR_SIZE);
            remaining -= taken.getCount() - leftover.getCount();
            if (!leftover.isEmpty()) {
                ItemStack notReturned = AssignedStorage.insert(chest, leftover);
                if (!notReturned.isEmpty()) {
                    Block.popResource(companion.level(), companion.blockPosition(), notReturned);
                }
                return;
            }
        }
    }

    private static Map<Item, Integer> takeableCounts(CompanionEntity companion, Container chest, Set<FoodListEntry> keptFood) {
        Map<Item, Integer> counts = new HashMap<>();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (!stack.isEmpty() && FoodRules.mayBeTakenFromAKitchen(companion, stack, keptFood)) {
                counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return counts;
    }
}
