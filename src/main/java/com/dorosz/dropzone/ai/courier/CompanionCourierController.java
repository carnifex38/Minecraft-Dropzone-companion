package com.dorosz.dropzone.ai.courier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

public final class CompanionCourierController {
    private CompanionCourierController() {}

    public static final int MAX_CARRY_PER_TRIP = 64;
    public static final int MAX_HAUL_STACKS_PER_TRIP = 9;
    private static final int COLLECT_CHESTS_TOGGLE_INDEX = 0;
    private static final int TRIP_TIMEOUT_TICKS = 600;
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
        return isCollectingCompanionChests(companion) && beginHaul(companion, level, state, jobSites, now);
    }

    public static boolean isCollectingCompanionChests(CompanionEntity companion) {
        boolean[] toggles = companion.getWorkJobSettings(WorkJob.COURIER).taskToggles();
        return COLLECT_CHESTS_TOGGLE_INDEX >= toggles.length || toggles[COLLECT_CHESTS_TOGGLE_INDEX];
    }

    private static boolean beginDelivery(
            CompanionEntity companion, ServerLevel level, CompanionCourierState state, List<WorkSiteMarkerBlockEntity> jobSites, long now
    ) {
        List<StorageNetwork.Source> sources = null;
        for (WorkSiteMarkerBlockEntity site : jobSites) {
            if (site.stockRules().isEmpty()) {
                continue;
            }
            List<BlockPos> containers = site.siteContainerPositions(level, now);
            if (containers.isEmpty()) {
                continue;
            }
            Map<Item, Integer> stock = siteStock(level, containers);
            for (CraftingBill rule : site.stockRules()) {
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
                    sources = StorageNetwork.sources(companion, level);
                }
                Optional<StorageNetwork.Source> source = StorageNetwork.findIn(sources, container -> AssignedStorage.hasItem(container, item));
                if (source.isEmpty() || !site.tryClaimDelivery(rule.item(), companion.getUUID(), now)) {
                    continue;
                }
                state.beginDelivery(site.getBlockPos(), item, Math.min(shortfall, MAX_CARRY_PER_TRIP));
                state.setPhase(CompanionCourierState.Phase.PICKUP);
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

    private static boolean beginHaul(
            CompanionEntity companion, ServerLevel level, CompanionCourierState state, List<WorkSiteMarkerBlockEntity> jobSites, long now
    ) {
        UUID owner = companion.getOwnerUUID();
        if (owner == null) {
            return false;
        }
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
        if (beginSiteHaul(companion, level, state, jobSites, storehouses, storehouseChests, neverCollect, now)) {
            return true;
        }
        Set<BlockPos> supplyChests = new HashSet<>(storehouseChests);
        for (WorkSiteMarkerBlockEntity site : jobSites) {
            supplyChests.addAll(site.siteContainerPositions(level, now));
        }

        List<CompanionEntity> workers = level.getEntitiesOfClass(
                CompanionEntity.class, haulArea(companion, level),
                worker -> owner.equals(worker.getOwnerUUID()) && worker.getHomeChestPos().isPresent()
        );
        workers.sort(Comparator.comparingDouble(companion::distanceToSqr));
        for (CompanionEntity worker : workers) {
            BlockPos chestPos = worker.getHomeChestPos().orElseThrow();
            if (isSupplyChest(level, chestPos, supplyChests) || worker.isHaulClaimedByAnother(companion.getUUID(), now)) {
                continue;
            }
            Optional<Container> chest = AssignedStorage.resolveChest(worker);
            if (chest.isEmpty()) {
                continue;
            }
            List<ItemStack> haulable = haulableStacks(neverCollect, worker, chest.get());
            if (haulable.isEmpty() || !anyStorehouseAccepts(level, storehouses, haulable, now)) {
                continue;
            }
            if (!worker.tryClaimHaul(companion.getUUID(), now)) {
                continue;
            }
            state.beginHaul(worker.getUUID(), neverCollect);
            state.setPhase(CompanionCourierState.Phase.PICKUP);
            state.chestVisit().beginRoute(List.of(chestPos));
            Dropzone.LOGGER.info(
                    "[dropzone-courier] {} collecting {} stacks from the chest of {} at {} for the storehouse",
                    companion.getUUID(), haulable.size(), worker.getUUID(), chestPos
            );
            return true;
        }
        return false;
    }

    private static boolean beginSiteHaul(
            CompanionEntity companion, ServerLevel level, CompanionCourierState state, List<WorkSiteMarkerBlockEntity> jobSites,
            List<WorkSiteMarkerBlockEntity> storehouses, Set<BlockPos> storehouseChests, Set<ResourceLocation> neverCollect, long now
    ) {
        for (WorkSiteMarkerBlockEntity site : jobSites) {
            if (site.isHaulClaimedByAnother(companion.getUUID(), now)) {
                continue;
            }
            Set<ResourceLocation> keptAtSite = new HashSet<>(neverCollect);
            keptAtSite.addAll(site.stockRuleItems());
            for (BlockPos chestPos : site.siteContainerPositions(level, now)) {
                if (isSupplyChest(level, chestPos, storehouseChests)) {
                    continue;
                }
                Optional<Container> chest = AssignedStorage.resolveContainerAt(level, chestPos);
                if (chest.isEmpty()) {
                    continue;
                }
                List<ItemStack> haulable = haulableStacks(keptAtSite, null, chest.get());
                if (haulable.isEmpty() || !anyStorehouseAccepts(level, storehouses, haulable, now)) {
                    continue;
                }
                if (!site.tryClaimHaul(companion.getUUID(), now)) {
                    break;
                }
                state.beginSiteHaul(site.getBlockPos(), keptAtSite);
                state.setPhase(CompanionCourierState.Phase.PICKUP);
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

    private static AABB haulArea(CompanionEntity companion, ServerLevel level) {
        return new AABB(StorageNetwork.logisticsOrigin(companion, level)).inflate(companion.getWorkRadius());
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

    private static List<ItemStack> haulableStacks(Set<ResourceLocation> protectedItems, @Nullable CompanionEntity worker, Container chest) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (!stack.isEmpty() && !isProtected(worker, protectedItems, stack)) {
                stacks.add(stack);
            }
        }
        return stacks;
    }

    private static boolean isProtected(@Nullable CompanionEntity worker, Set<ResourceLocation> protectedItems, ItemStack stack) {
        return protectedItems.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                || (worker != null && CompanionBreakController.isReservedCargo(worker, stack));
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
        boolean tripOver = ChestTripController.tick(companion, ticks, TRIP_TIMEOUT_TICKS, state.chestVisit(), chest -> pickUp(companion, level, chest, state));
        if (!tripOver) {
            return;
        }
        Optional<BlockPos> destination = state.taskKind() == CompanionCourierState.TaskKind.HAUL
                ? haulDestination(companion, level, state)
                : deliveryDestination(companion, level, state);
        if (destination.isEmpty()) {
            finishTask(companion, level, state, false, "nothing could be picked up or nowhere to put it");
            return;
        }
        state.setPhase(CompanionCourierState.Phase.DELIVER);
        state.chestVisit().beginRoute(List.of(destination.get()));
    }

    private static void pickUp(CompanionEntity companion, ServerLevel level, Container chest, CompanionCourierState state) {
        if (state.taskKind() == CompanionCourierState.TaskKind.HAUL) {
            pickUpHaul(companion, level, chest, state);
            return;
        }
        Item item = state.item();
        if (item == null) {
            return;
        }
        int wanted = state.amount() - AssignedStorage.cargoCounts(companion).getOrDefault(item, 0);
        if (wanted <= 0) {
            return;
        }
        ItemStack extracted = AssignedStorage.extract(chest, item, wanted);
        if (extracted.isEmpty()) {
            return;
        }
        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, extracted);
        if (!remainder.isEmpty()) {
            AssignedStorage.insert(chest, remainder);
        }
    }

    private static void pickUpHaul(CompanionEntity companion, ServerLevel level, Container chest, CompanionCourierState state) {
        UUID workerId = state.haulWorker();
        Entity workerEntity = workerId == null ? null : level.getEntity(workerId);
        CompanionEntity worker = workerEntity instanceof CompanionEntity found ? found : null;
        if (workerId != null && worker == null) {
            return;
        }
        int taken = 0;
        for (int slot = 0; slot < chest.getContainerSize() && taken < MAX_HAUL_STACKS_PER_TRIP; slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.isEmpty() || isProtected(worker, state.protectedItems(), stack)) {
                continue;
            }
            ItemStack moving = stack.copy();
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, moving);
            if (remainder.getCount() == moving.getCount()) {
                break;
            }
            chest.setItem(slot, remainder);
            state.haulItems().add(stack.getItem());
            taken++;
        }
        chest.setChanged();
    }

    private static Optional<BlockPos> deliveryDestination(CompanionEntity companion, ServerLevel level, CompanionCourierState state) {
        Item item = state.item();
        int carried = item == null ? 0 : AssignedStorage.cargoCounts(companion).getOrDefault(item, 0);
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
        ItemStack goods = AssignedStorage.extractFromCargo(companion, item, state.amount());
        if (goods.isEmpty()) {
            return;
        }
        ItemStack remainder = AssignedStorage.insert(chest, goods);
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
        UUID workerId = state.haulWorker();
        if (workerId != null && level.getEntity(workerId) instanceof CompanionEntity worker) {
            worker.releaseHaul(companion.getUUID());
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
