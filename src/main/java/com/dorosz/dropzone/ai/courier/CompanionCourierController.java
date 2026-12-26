package com.dorosz.dropzone.ai.courier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.worksite.CraftingBill;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class CompanionCourierController {
    private CompanionCourierController() {}

    public static final int MAX_CARRY_PER_TRIP = 64;
    public static final int MAX_HAUL_STACKS_PER_TRIP = 9;
    private static final int COLLECT_CHESTS_TOGGLE_INDEX = 0;
    private static final int TRIP_TIMEOUT_TICKS = 600;
    public static final int CHEST_NOT_REACHED_TICKS = 6000;
    private static final int RECURRING_LOG_SAMPLE_TICKS = 100;

    public static boolean isActive(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return false;
        }
        CompanionCourierState state = companion.getCourierState();
        if (state.phase() != CompanionCourierState.Phase.IDLE) {
            return true;
        }
        long now = level.getGameTime();
        List<WorkSiteMarkerBlockEntity> jobSites = ownerJobSites(companion, level);
        if (beginDelivery(companion, level, state, jobSites, now)) {
            return true;
        }
        return isCollectingSiteChests(companion) && beginHaul(companion, level, state, jobSites, now);
    }

    public static boolean isCollectingSiteChests(CompanionEntity companion) {
        return companion.isWorkToggleOn(WorkJob.COURIER, COLLECT_CHESTS_TOGGLE_INDEX);
    }

    private static boolean beginDelivery(
            CompanionEntity companion, ServerLevel level, CompanionCourierState state, List<WorkSiteMarkerBlockEntity> jobSites, long now
    ) {
        List<StorageNetwork.Source> sources = null;
        for (WorkSiteMarkerBlockEntity site : jobSites) {
            Set<Item> plannedSeeds = FieldSeedReserve.plannedSeeds(level, site);
            if (site.stockRules().isEmpty() && plannedSeeds.isEmpty()) {
                continue;
            }
            List<BlockPos> containers = site.siteContainerPositions(level, now);
            if (containers.isEmpty()) {
                continue;
            }
            Map<Item, Integer> stock = siteStock(level, containers);
            for (CraftingBill rule : wantedAtTheSite(site, plannedSeeds, stock)) {
                Item item = BuiltInRegistries.ITEM.get(rule.item());
                if (item == Items.AIR) {
                    continue;
                }
                int shortfall = rule.count() - stock.getOrDefault(item, 0);
                if (shortfall <= 0 || site.isDeliveryClaimedByAnother(rule.item(), companion.getUUID(), now)
                        || !anySiteChestAccepts(level, containers, item)) {
                    continue;
                }
                if (sources == null) {
                    sources = StorageNetwork.sources(companion, level, null);
                }
                Optional<StorageNetwork.Source> source = findSourceOutside(level, sources, containers, state.chestsNotReached(now), item);
                if (source.isEmpty() || !site.tryClaimDelivery(rule.item(), companion.getUUID(), now)) {
                    continue;
                }
                state.beginDelivery(site.getBlockPos(), item, Math.min(shortfall, MAX_CARRY_PER_TRIP));
                state.setPhase(CompanionCourierState.Phase.PICKUP);
                state.beginPickupAt(source.get().pos());
                state.chestVisit().beginRoute(List.of(source.get().pos()));
                Dropzone.LOGGER.info(
                        "[dropzone-courier] {} delivering {} x {} to the site at {} from {}",
                        companion.getUUID(), state.amount(), rule.item(), site.getBlockPos(), source.get().pos()
                );
                return true;
            }
        }
        return false;
    }

    private static List<CraftingBill> wantedAtTheSite(WorkSiteMarkerBlockEntity site, Set<Item> plannedSeeds, Map<Item, Integer> stock) {
        List<CraftingBill> wanted = new ArrayList<>(site.stockRules());
        Set<ResourceLocation> stocked = site.stockRuleItems();
        for (Item seed : plannedSeeds) {
            ResourceLocation seedId = BuiltInRegistries.ITEM.getKey(seed);
            if (!stocked.contains(seedId) && stock.getOrDefault(seed, 0) == 0) {
                wanted.add(new CraftingBill(seedId, CraftingBill.Mode.UNTIL_HAVE, FieldSeedReserve.KEPT_PER_SEED));
            }
        }
        return wanted;
    }

    private static Optional<StorageNetwork.Source> findSourceOutside(
            ServerLevel level, List<StorageNetwork.Source> sources, List<BlockPos> destinationChests, Set<BlockPos> chestsNotReached, Item item
    ) {
        for (StorageNetwork.Source source : sources) {
            boolean isDestination = destinationChests.stream().anyMatch(chest -> AssignedStorage.isSameContainer(level, chest, source.pos()));
            if (!isDestination && !isSupplyChest(level, source.pos(), chestsNotReached) && AssignedStorage.hasItem(source.container(), item)) {
                return Optional.of(source);
            }
        }
        return Optional.empty();
    }

    private static boolean beginHaul(
            CompanionEntity companion, ServerLevel level, CompanionCourierState state, List<WorkSiteMarkerBlockEntity> jobSites, long now
    ) {
        List<WorkSiteMarkerBlockEntity> storehouses = StorageNetwork.receivingStorehousesFor(companion, level);
        Set<BlockPos> storehouseChests = new HashSet<>();
        Set<ResourceLocation> neverCollect = new HashSet<>();
        for (WorkSiteMarkerBlockEntity storehouse : storehouses) {
            storehouseChests.addAll(storehouse.storehouseContainerPositions(level, now));
            neverCollect.addAll(storehouse.neverCollect());
        }
        if (storehouseChests.isEmpty()) {
            return false;
        }
        Map<BlockPos, Set<ResourceLocation>> stockItemsByChest = stockItemsByChest(level, jobSites, now);
        Map<BlockPos, Set<Item>> fieldSeedsByChest = fieldSeedsByChest(level, jobSites, now);
        for (WorkSiteMarkerBlockEntity site : jobSites) {
            if (site.isHaulClaimedByAnother(companion.getUUID(), now)) {
                continue;
            }
            for (BlockPos chestPos : site.siteContainerPositions(level, now)) {
                if (isSupplyChest(level, chestPos, storehouseChests) || isSupplyChest(level, chestPos, state.chestsNotReached(now))) {
                    continue;
                }
                Optional<Container> chest = AssignedStorage.resolveContainerAt(level, chestPos);
                if (chest.isEmpty()) {
                    continue;
                }
                Set<ResourceLocation> keptAtChest = new HashSet<>(neverCollect);
                keptAtChest.addAll(stockItemsByChest.getOrDefault(chestPos, Set.of()));
                Set<Item> seedsKeptAtChest = fieldSeedsByChest.getOrDefault(chestPos, Set.of());
                List<ItemStack> haulable = haulableStacks(keptAtChest, seedsKeptAtChest, chest.get());
                if (haulable.isEmpty() || !anyStorehouseAccepts(level, storehouses, haulable, now)) {
                    continue;
                }
                if (!site.tryClaimHaul(companion.getUUID(), now)) {
                    break;
                }
                state.beginHaul(site.getBlockPos(), keptAtChest, seedsKeptAtChest);
                state.setPhase(CompanionCourierState.Phase.PICKUP);
                state.beginPickupAt(chestPos);
                state.chestVisit().beginRoute(List.of(chestPos));
                Dropzone.LOGGER.info(
                        "[dropzone-courier] {} collecting {} stacks of output from the chest at {} beside the site at {} for the storehouse",
                        companion.getUUID(), haulable.size(), chestPos, site.getBlockPos()
                );
                return true;
            }
        }
        return false;
    }

    private static Map<BlockPos, Set<ResourceLocation>> stockItemsByChest(ServerLevel level, List<WorkSiteMarkerBlockEntity> jobSites, long now) {
        Map<BlockPos, Set<ResourceLocation>> stockItems = new HashMap<>();
        for (WorkSiteMarkerBlockEntity site : jobSites) {
            Set<ResourceLocation> siteStockItems = new HashSet<>(site.stockRuleItems());
            siteStockItems.addAll(SiteWorkingMaterials.of(level, site));
            if (siteStockItems.isEmpty()) {
                continue;
            }
            for (BlockPos chestPos : site.siteContainerPositions(level, now)) {
                stockItems.computeIfAbsent(chestPos, pos -> new HashSet<>()).addAll(siteStockItems);
            }
        }
        return stockItems;
    }

    private static Map<BlockPos, Set<Item>> fieldSeedsByChest(ServerLevel level, List<WorkSiteMarkerBlockEntity> jobSites, long now) {
        Map<BlockPos, Set<Item>> seedsByChest = new HashMap<>();
        for (WorkSiteMarkerBlockEntity site : jobSites) {
            Set<Item> seeds = SiteWorkingMaterials.keptByTheStack(level, site);
            if (seeds.isEmpty()) {
                continue;
            }
            for (BlockPos chestPos : site.siteContainerPositions(level, now)) {
                seedsByChest.computeIfAbsent(chestPos, pos -> new HashSet<>()).addAll(seeds);
            }
        }
        return seedsByChest;
    }

    private static boolean isSupplyChest(ServerLevel level, BlockPos chestPos, Set<BlockPos> supplyChests) {
        for (BlockPos supply : supplyChests) {
            if (AssignedStorage.isSameContainer(level, supply, chestPos)) {
                return true;
            }
        }
        return false;
    }

    private static boolean anySiteChestAccepts(ServerLevel level, List<BlockPos> containers, Item item) {
        List<ItemStack> sample = List.of(new ItemStack(item));
        for (BlockPos pos : containers) {
            Optional<Container> container = AssignedStorage.resolveContainerAt(level, pos);
            if (container.isPresent() && AssignedStorage.canAcceptAny(container.get(), sample)) {
                return true;
            }
        }
        return false;
    }

    private static List<ItemStack> haulableStacks(Set<ResourceLocation> protectedItems, Set<Item> seedsKeptAtChest, Container chest) {
        List<ItemStack> stacks = new ArrayList<>();
        Map<Item, Integer> seedStillToLeave = seedStillToLeave(seedsKeptAtChest);
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.isEmpty() || isProtected(protectedItems, stack)) {
                continue;
            }
            int movable = stack.getCount() - leaveSeedBehind(seedStillToLeave, stack);
            if (movable > 0) {
                stacks.add(stack.copyWithCount(movable));
            }
        }
        return stacks;
    }

    private static Map<Item, Integer> seedStillToLeave(Set<Item> seedsKeptAtChest) {
        Map<Item, Integer> stillToLeave = new HashMap<>();
        for (Item seed : seedsKeptAtChest) {
            stillToLeave.put(seed, FieldSeedReserve.KEPT_PER_SEED);
        }
        return stillToLeave;
    }

    private static int leaveSeedBehind(Map<Item, Integer> seedStillToLeave, ItemStack stack) {
        int stillToLeave = seedStillToLeave.getOrDefault(stack.getItem(), 0);
        if (stillToLeave <= 0 || !AssignedStorage.isPlainMaterial(stack)) {
            return 0;
        }
        int left = Math.min(stillToLeave, stack.getCount());
        seedStillToLeave.put(stack.getItem(), stillToLeave - left);
        return left;
    }

    private static boolean isProtected(Set<ResourceLocation> protectedItems, ItemStack stack) {
        return protectedItems.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private static boolean anyStorehouseAccepts(ServerLevel level, List<WorkSiteMarkerBlockEntity> storehouses, List<ItemStack> stacks, long now) {
        return storehouseChestFor(level, storehouses, stacks, now).isPresent();
    }

    private static Optional<BlockPos> storehouseChestFor(ServerLevel level, List<WorkSiteMarkerBlockEntity> storehouses, List<ItemStack> stacks, long now) {
        for (WorkSiteMarkerBlockEntity storehouse : storehouses) {
            for (BlockPos pos : storehouse.storehouseContainerPositions(level, now)) {
                Optional<Container> container = AssignedStorage.resolveContainerAt(level, pos);
                if (container.isPresent() && AssignedStorage.canAcceptAny(container.get(), stacks)) {
                    return Optional.of(pos);
                }
            }
        }
        return Optional.empty();
    }

    private static List<WorkSiteMarkerBlockEntity> ownerJobSites(CompanionEntity companion, ServerLevel level) {
        return StorageNetwork.ownedSitesNear(companion, level, site -> !site.isStorehouse());
    }

    private static Map<Item, Integer> siteStock(ServerLevel level, List<BlockPos> containers) {
        Map<Item, Integer> stock = new LinkedHashMap<>();
        for (BlockPos pos : containers) {
            AssignedStorage.resolveContainerAt(level, pos)
                    .ifPresent(container -> AssignedStorage.containerCounts(container).forEach((item, count) -> stock.merge(item, count, Integer::sum)));
        }
        return stock;
    }

    public static void tick(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return;
        }
        CompanionCourierState state = companion.getCourierState();
        switch (state.phase()) {
            case IDLE -> {
            }
            case PICKUP -> tickPickup(companion, level, state);
            case DELIVER -> tickDeliver(companion, level, state);
        }
    }

    private static void tickPickup(CompanionEntity companion, ServerLevel level, CompanionCourierState state) {
        int ticks = state.incrementTripTicks();
        boolean tripOver = ChestTripController.tick(companion, ticks, TRIP_TIMEOUT_TICKS, state.chestVisit(), chest -> pickUp(companion, chest, state));
        if (!tripOver) {
            return;
        }
        Optional<BlockPos> destination = state.taskKind() == CompanionCourierState.TaskKind.HAUL
                ? haulDestination(companion, level, state)
                : deliveryDestination(companion, level, state);
        if (destination.isEmpty()) {
            state.rememberIfThePickupChestWasNeverReached(level.getGameTime() + CHEST_NOT_REACHED_TICKS);
            finishTask(companion, level, state, false, "nothing could be picked up or nowhere to put it");
            return;
        }
        state.setPhase(CompanionCourierState.Phase.DELIVER);
        state.chestVisit().beginRoute(List.of(destination.get()));
    }

    private static void pickUp(CompanionEntity companion, Container chest, CompanionCourierState state) {
        state.pickupChestOpened();
        if (state.taskKind() == CompanionCourierState.TaskKind.HAUL) {
            pickUpHaul(companion, chest, state);
            return;
        }
        Item item = state.item();
        if (item == null) {
            return;
        }
        int wanted = state.amount() - state.loaded();
        if (wanted <= 0) {
            return;
        }
        ItemStack extracted = AssignedStorage.extract(chest, item, wanted);
        if (extracted.isEmpty()) {
            return;
        }
        int extractedCount = extracted.getCount();
        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, extracted);
        state.addLoaded(extractedCount - remainder.getCount());
        if (!remainder.isEmpty()) {
            AssignedStorage.insert(chest, remainder);
        }
    }

    private static void pickUpHaul(CompanionEntity companion, Container chest, CompanionCourierState state) {
        int taken = 0;
        Map<Item, Integer> seedStillToLeave = seedStillToLeave(state.seedsKeptAtTheChest());
        for (int slot = 0; slot < chest.getContainerSize() && taken < MAX_HAUL_STACKS_PER_TRIP; slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.isEmpty() || isProtected(state.protectedItems(), stack)) {
                continue;
            }
            int left = leaveSeedBehind(seedStillToLeave, stack);
            int movable = stack.getCount() - left;
            if (movable <= 0) {
                continue;
            }
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, stack.copyWithCount(movable));
            if (remainder.getCount() == movable) {
                break;
            }
            chest.setItem(slot, stack.copyWithCount(left + remainder.getCount()));
            state.haulItems().add(stack.getItem());
            taken++;
        }
        chest.setChanged();
    }

    private static Optional<BlockPos> deliveryDestination(CompanionEntity companion, ServerLevel level, CompanionCourierState state) {
        Item item = state.item();
        int carried = item == null ? 0 : Math.min(state.loaded(), AssignedStorage.cargoCounts(companion).getOrDefault(item, 0));
        if (carried <= 0) {
            return Optional.empty();
        }
        WorkSiteMarkerBlockEntity site = resolveSite(level, state.sitePos());
        if (site == null) {
            return Optional.empty();
        }
        state.setAmount(Math.min(state.amount(), carried));
        List<ItemStack> outgoing = List.of(new ItemStack(item, Math.min(carried, item.getDefaultMaxStackSize())));
        for (BlockPos pos : site.siteContainerPositions(level, level.getGameTime())) {
            Optional<Container> container = AssignedStorage.resolveContainerAt(level, pos);
            if (container.isPresent() && AssignedStorage.canAcceptAny(container.get(), outgoing)) {
                return Optional.of(pos);
            }
        }
        return Optional.empty();
    }

    private static Optional<BlockPos> haulDestination(CompanionEntity companion, ServerLevel level, CompanionCourierState state) {
        List<ItemStack> carried = AssignedStorage.depositableCargo(companion, stack -> !state.haulItems().contains(stack.getItem()));
        if (carried.isEmpty()) {
            return Optional.empty();
        }
        return storehouseChestFor(level, StorageNetwork.receivingStorehousesFor(companion, level), carried, level.getGameTime());
    }

    private static void tickDeliver(CompanionEntity companion, ServerLevel level, CompanionCourierState state) {
        if (!state.chestVisit().isOpen() && !state.chestVisit().hasRoute()) {
            Optional<BlockPos> destination = state.taskKind() == CompanionCourierState.TaskKind.HAUL
                    ? haulDestination(companion, level, state)
                    : deliveryDestination(companion, level, state);
            if (destination.isEmpty()) {
                finishTask(companion, level, state, false, "the goods could not be taken the rest of the way after an interruption");
                return;
            }
            state.chestVisit().beginRoute(List.of(destination.get()));
        }
        int ticks = state.incrementTripTicks();
        boolean tripOver = ChestTripController.tick(companion, ticks, TRIP_TIMEOUT_TICKS, state.chestVisit(), chest -> deliver(companion, chest, state));
        if (tripOver) {
            finishTask(companion, level, state, true, "delivered");
        }
    }

    private static void deliver(CompanionEntity companion, Container chest, CompanionCourierState state) {
        if (state.taskKind() == CompanionCourierState.TaskKind.HAUL) {
            AssignedStorage.depositCargo(companion, chest, stack -> !state.haulItems().contains(stack.getItem()));
            return;
        }
        Item item = state.item();
        if (item == null) {
            return;
        }
        ItemStack goods = AssignedStorage.extractFromCargo(companion, item, Math.min(state.amount(), state.loaded()));
        if (goods.isEmpty()) {
            return;
        }
        int offeredCount = goods.getCount();
        ItemStack remainder = AssignedStorage.insert(chest, goods);
        state.removeLoaded(offeredCount - remainder.getCount());
        if (!remainder.isEmpty()) {
            AssignedStorage.insertIntoCargo(companion, remainder);
        }
    }

    private static void finishTask(CompanionEntity companion, ServerLevel level, CompanionCourierState state, boolean completed, String outcome) {
        releaseClaims(companion, level, state);
        if (completed || level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
            Dropzone.LOGGER.info("[dropzone-courier] {} finished its {} task: {}", companion.getUUID(), state.taskKind(), outcome);
        }
        state.clearTask();
        companion.markWorkCheckpoint();
    }

    private static void releaseClaims(CompanionEntity companion, ServerLevel level, CompanionCourierState state) {
        WorkSiteMarkerBlockEntity site = resolveSite(level, state.sitePos());
        if (site != null && state.item() != null) {
            site.releaseDelivery(BuiltInRegistries.ITEM.getKey(state.item()), companion.getUUID());
        }
        if (site != null && state.taskKind() == CompanionCourierState.TaskKind.HAUL) {
            site.releaseHaul(companion.getUUID());
        }
    }

    @Nullable
    private static WorkSiteMarkerBlockEntity resolveSite(ServerLevel level, @Nullable BlockPos sitePos) {
        if (sitePos == null || !level.isAreaLoaded(sitePos, 0)) {
            return null;
        }
        return level.getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site ? site : null;
    }

    public static void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionCourierState state = companion.getCourierState();
        ChestTripController.abandon(companion, state.chestVisit());
        if (reason == ControlLossReason.INTERRUPTED) {
            return;
        }
        if (companion.level() instanceof ServerLevel level) {
            releaseClaims(companion, level, state);
        }
        state.clearTask();
    }

    public static void debugReset(CompanionEntity companion) {
        CompanionCourierState state = companion.getCourierState();
        ChestTripController.abandon(companion, state.chestVisit());
        if (companion.level() instanceof ServerLevel level) {
            releaseClaims(companion, level, state);
        }
        state.clearTask();
        state.forgetChestsNotReached();
    }

    public static boolean isReservedGoods(CompanionEntity companion, ItemStack stack) {
        CompanionCourierState state = companion.getCourierState();
        if (state.phase() == CompanionCourierState.Phase.IDLE) {
            return false;
        }
        return switch (state.taskKind()) {
            case DELIVERY -> state.item() != null && stack.is(state.item());
            case HAUL -> state.haulItems().contains(stack.getItem());
            case NONE -> false;
        };
    }
}
