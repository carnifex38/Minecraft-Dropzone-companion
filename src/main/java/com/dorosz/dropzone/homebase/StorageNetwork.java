package com.dorosz.dropzone.homebase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.ToIntBiFunction;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.worksite.SiteAcceptance;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class StorageNetwork {
    private StorageNetwork() {}

    private static final int MAX_DEPOSIT_STOPS = 4;

    public record Source(BlockPos pos, Container container) {}

    public static BlockPos logisticsOrigin(CompanionEntity companion, ServerLevel level) {
        boolean homeIsHere = companion.getHomePos().isPresent() && companion.getHomeDimension() != null
                && level.dimension().equals(companion.getHomeDimension());
        return homeIsHere ? companion.getHomePos().get() : companion.blockPosition();
    }

    public static List<WorkSiteMarkerBlockEntity> ownedSitesNear(
            CompanionEntity companion, ServerLevel level, Predicate<WorkSiteMarkerBlockEntity> filter
    ) {
        UUID owner = companion.getOwnerUUID();
        if (owner == null) {
            return List.of();
        }
        return WorkSiteFinder.sitesNear(
                level, logisticsOrigin(companion, level), companion.getWorkRadius(), site -> owner.equals(site.placedBy()) && filter.test(site)
        );
    }

    public static List<WorkSiteMarkerBlockEntity> storehousesFor(CompanionEntity companion, ServerLevel level) {
        return ownedSitesNear(companion, level, WorkSiteMarkerBlockEntity::isStorehouse);
    }

    public static List<WorkSiteMarkerBlockEntity> receivingStorehousesFor(CompanionEntity companion, ServerLevel level) {
        return ownedSitesNear(companion, level, site -> site.isStorehouse() && site.receivesDeposits());
    }

    public static List<Source> sources(CompanionEntity companion, ServerLevel level) {
        return sources(companion, level, activeSite(companion, level));
    }

    public static List<Source> sources(CompanionEntity companion, ServerLevel level, @Nullable WorkSiteMarkerBlockEntity site) {
        List<Source> sources = new ArrayList<>();
        Set<BlockPos> listed = new HashSet<>();
        long now = level.getGameTime();
        if (site != null && !site.isStorehouse()) {
            for (BlockPos pos : site.siteContainerPositions(level, now)) {
                addSource(level, sources, listed, pos);
            }
        }
        for (WorkSiteMarkerBlockEntity storehouse : storehousesFor(companion, level)) {
            for (BlockPos pos : storehouse.storehouseContainerPositions(level, now)) {
                addSource(level, sources, listed, pos);
            }
        }
        return sources;
    }

    private static void addSource(ServerLevel level, List<Source> sources, Set<BlockPos> listed, BlockPos pos) {
        if (!listed.add(pos)) {
            return;
        }
        AssignedStorage.resolveContainerAt(level, pos).ifPresent(container -> sources.add(new Source(pos, container)));
    }

    @Nullable
    private static WorkSiteMarkerBlockEntity activeSite(CompanionEntity companion, ServerLevel level) {
        Optional<BlockPos> sitePos = companion.activeWorkSitePos();
        if (sitePos.isEmpty() || !level.isAreaLoaded(sitePos.get(), 0)) {
            return null;
        }
        return level.getBlockEntity(sitePos.get()) instanceof WorkSiteMarkerBlockEntity site && !site.isStorehouse() ? site : null;
    }

    public static Map<Item, Integer> materialCounts(List<Source> sources) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (Source source : sources) {
            AssignedStorage.containerMaterialCounts(source.container()).forEach((item, count) -> counts.merge(item, count, Integer::sum));
        }
        return counts;
    }

    public static Optional<Source> findSourceWithItem(CompanionEntity companion, ServerLevel level, Item item) {
        return findSource(companion, level, container -> AssignedStorage.hasItem(container, item));
    }

    public static Optional<Source> findSource(CompanionEntity companion, ServerLevel level, Predicate<Container> hasWhatIsNeeded) {
        return findIn(sources(companion, level), hasWhatIsNeeded);
    }

    public static Optional<Source> findIn(List<Source> sources, Predicate<Container> hasWhatIsNeeded) {
        for (Source source : sources) {
            if (hasWhatIsNeeded.test(source.container())) {
                return Optional.of(source);
            }
        }
        return Optional.empty();
    }

    public static boolean beginWithdrawRoute(CompanionEntity companion, ServerLevel level, ChestVisit visit, Item item) {
        return beginWithdrawRoute(companion, level, visit, item, activeSite(companion, level));
    }

    public static boolean beginWithdrawRoute(
            CompanionEntity companion, ServerLevel level, ChestVisit visit, Item item, @Nullable WorkSiteMarkerBlockEntity site
    ) {
        return beginWithdrawRoute(companion, level, visit, container -> AssignedStorage.hasItem(container, item), site);
    }

    public static boolean beginWithdrawRoute(CompanionEntity companion, ServerLevel level, ChestVisit visit, Predicate<Container> hasWhatIsNeeded) {
        return beginWithdrawRoute(companion, level, visit, hasWhatIsNeeded, activeSite(companion, level));
    }

    public static boolean beginWithdrawRoute(
            CompanionEntity companion, ServerLevel level, ChestVisit visit, Predicate<Container> hasWhatIsNeeded, @Nullable WorkSiteMarkerBlockEntity site
    ) {
        Optional<Source> source = findIn(sources(companion, level, site), hasWhatIsNeeded);
        source.ifPresent(found -> visit.beginRoute(List.of(found.pos())));
        return source.isPresent();
    }

    public static List<BlockPos> planWithdrawalRoute(List<Source> sources, Map<Item, Integer> needs) {
        return planWithdrawalRoute(sources, needs, AssignedStorage::countItem);
    }

    public static List<BlockPos> planMaterialWithdrawalRoute(List<Source> sources, Map<Item, Integer> needs) {
        return planWithdrawalRoute(sources, needs, AssignedStorage::countMaterial);
    }

    private static List<BlockPos> planWithdrawalRoute(List<Source> sources, Map<Item, Integer> needs, ToIntBiFunction<Container, Item> countIn) {
        Map<Item, Integer> remaining = new HashMap<>();
        needs.forEach((item, count) -> {
            if (count > 0) {
                remaining.put(item, count);
            }
        });
        List<BlockPos> route = new ArrayList<>();
        for (Source source : sources) {
            if (remaining.isEmpty()) {
                break;
            }
            boolean useful = false;
            for (Map.Entry<Item, Integer> need : new ArrayList<>(remaining.entrySet())) {
                int available = countIn.applyAsInt(source.container(), need.getKey());
                if (available <= 0) {
                    continue;
                }
                useful = true;
                int left = need.getValue() - available;
                if (left <= 0) {
                    remaining.remove(need.getKey());
                } else {
                    remaining.put(need.getKey(), left);
                }
            }
            if (useful) {
                route.add(source.pos());
            }
        }
        return route;
    }

    @Nullable
    public static WorkSiteMarkerBlockEntity depositSite(CompanionEntity companion, ServerLevel level) {
        WorkSiteMarkerBlockEntity active = activeSite(companion, level);
        if (active != null) {
            return active;
        }
        Optional<BlockPos> lastWorked = companion.lastWorkSitePos();
        if (lastWorked.isEmpty() || !level.isAreaLoaded(lastWorked.get(), 0)) {
            return null;
        }
        return level.getBlockEntity(lastWorked.get()) instanceof WorkSiteMarkerBlockEntity site && !site.isStorehouse() ? site : null;
    }

    public static List<BlockPos> depositRoute(CompanionEntity companion, ServerLevel level, Predicate<ItemStack> keepInCargo) {
        List<ItemStack> outgoing = AssignedStorage.depositableCargo(companion, keepInCargo);
        if (outgoing.isEmpty()) {
            return List.of();
        }
        long now = level.getGameTime();
        List<WorkSiteMarkerBlockEntity> receiving = receivingStorehousesFor(companion, level);
        List<BlockPos> route = new ArrayList<>();
        List<ItemStack> remaining = outgoing;
        WorkSiteMarkerBlockEntity site = depositSite(companion, level);
        if (site != null) {
            Predicate<ItemStack> siteTakes = siteTakes(site, hasStorehouseChest(level, receiving, now));
            List<ItemStack> siteOutgoing = outgoing.stream().filter(siteTakes).toList();
            Optional<BlockPos> siteChest = firstAccepting(level, siteOnlyChests(level, site, receiving, now), siteOutgoing);
            if (siteChest.isPresent()) {
                route.add(siteChest.get());
                remaining = new ArrayList<>(outgoing.stream().filter(siteTakes.negate()).toList());
                remaining.addAll(leftoverAt(level, siteChest.get(), siteOutgoing));
            }
        }
        appendStorehouseStops(level, receiving, remaining, route);
        return route;
    }

    public static List<BlockPos> storehouseDepositRoute(CompanionEntity companion, ServerLevel level, Predicate<ItemStack> keepInCargo) {
        List<ItemStack> outgoing = AssignedStorage.depositableCargo(companion, keepInCargo);
        List<BlockPos> route = new ArrayList<>();
        if (!outgoing.isEmpty()) {
            appendStorehouseStops(level, receivingStorehousesFor(companion, level), outgoing, route);
        }
        return route;
    }

    private static void appendStorehouseStops(
            ServerLevel level, List<WorkSiteMarkerBlockEntity> receiving, List<ItemStack> outgoing, List<BlockPos> route
    ) {
        long now = level.getGameTime();
        List<ItemStack> remaining = outgoing;
        for (WorkSiteMarkerBlockEntity storehouse : receiving) {
            for (BlockPos pos : storehouse.storehouseContainerPositions(level, now)) {
                if (remaining.isEmpty() || route.size() >= MAX_DEPOSIT_STOPS) {
                    return;
                }
                Optional<Container> container = AssignedStorage.resolveContainerAt(level, pos);
                if (container.isEmpty()) {
                    continue;
                }
                List<ItemStack> leftover = AssignedStorage.leftoverAfterInserting(container.get(), remaining);
                if (totalCount(leftover) < totalCount(remaining)) {
                    route.add(pos);
                    remaining = leftover;
                }
            }
        }
    }

    private static boolean hasStorehouseChest(ServerLevel level, List<WorkSiteMarkerBlockEntity> receiving, long now) {
        return receiving.stream().anyMatch(storehouse -> !storehouse.storehouseContainerPositions(level, now).isEmpty());
    }

    private static Predicate<ItemStack> siteTakes(WorkSiteMarkerBlockEntity site, boolean storehouseHasAChest) {
        return storehouseHasAChest ? stack -> SiteAcceptance.accepts(site, stack) : stack -> !stack.isEmpty();
    }

    private static List<ItemStack> leftoverAt(ServerLevel level, BlockPos pos, List<ItemStack> stacks) {
        return AssignedStorage.resolveContainerAt(level, pos)
                .map(container -> AssignedStorage.leftoverAfterInserting(container, stacks))
                .orElse(stacks);
    }

    private static int totalCount(List<ItemStack> stacks) {
        return stacks.stream().mapToInt(ItemStack::getCount).sum();
    }

    public static Predicate<ItemStack> keepAtChest(
            CompanionEntity companion, ServerLevel level, BlockPos chestPos, Predicate<ItemStack> keepInCargo
    ) {
        WorkSiteMarkerBlockEntity site = depositSite(companion, level);
        if (site == null) {
            return keepInCargo;
        }
        long now = level.getGameTime();
        List<WorkSiteMarkerBlockEntity> receiving = receivingStorehousesFor(companion, level);
        boolean isSiteOnlyChest = siteOnlyChests(level, site, receiving, now).stream()
                .anyMatch(pos -> AssignedStorage.isSameContainer(level, pos, chestPos));
        if (!isSiteOnlyChest) {
            return keepInCargo;
        }
        Predicate<ItemStack> siteTakes = siteTakes(site, hasStorehouseChest(level, receiving, now));
        return stack -> keepInCargo.test(stack) || !siteTakes.test(stack);
    }

    private static List<BlockPos> siteOnlyChests(
            ServerLevel level, WorkSiteMarkerBlockEntity site, List<WorkSiteMarkerBlockEntity> receiving, long now
    ) {
        List<BlockPos> siteChests = site.siteContainerPositions(level, now);
        if (siteChests.isEmpty() || receiving.isEmpty()) {
            return siteChests;
        }
        List<BlockPos> storehouseChests = new ArrayList<>();
        for (WorkSiteMarkerBlockEntity storehouse : receiving) {
            storehouseChests.addAll(storehouse.storehouseContainerPositions(level, now));
        }
        return siteChests.stream()
                .filter(pos -> storehouseChests.stream().noneMatch(other -> AssignedStorage.isSameContainer(level, pos, other)))
                .toList();
    }

    private static Optional<BlockPos> firstAccepting(ServerLevel level, List<BlockPos> positions, List<ItemStack> outgoing) {
        for (BlockPos pos : positions) {
            Optional<Container> container = AssignedStorage.resolveContainerAt(level, pos);
            if (container.isPresent() && AssignedStorage.canAcceptAny(container.get(), outgoing)) {
                return Optional.of(pos);
            }
        }
        return Optional.empty();
    }

    public static boolean hasDepositTarget(CompanionEntity companion, ServerLevel level, Predicate<ItemStack> keepInCargo) {
        long now = level.getGameTime();
        if (hasStorehouseChest(level, receivingStorehousesFor(companion, level), now)) {
            return true;
        }
        WorkSiteMarkerBlockEntity site = depositSite(companion, level);
        return site != null && !site.siteContainerPositions(level, now).isEmpty()
                && AssignedStorage.depositableCargo(companion, keepInCargo).stream().anyMatch(siteTakes(site, false));
    }
}
