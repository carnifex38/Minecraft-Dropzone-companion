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

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class StorageNetwork {
    private StorageNetwork() {}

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
        Optional<BlockPos> homeChest = companion.getHomeChestPos();
        long now = level.getGameTime();
        if (site != null && !site.isStorehouse()) {
            for (BlockPos pos : site.siteContainerPositions(level, now)) {
                if (homeChest.isPresent() && AssignedStorage.isSameContainer(level, pos, homeChest.get())) {
                    continue;
                }
                addSource(level, sources, listed, pos);
            }
        }
        AssignedStorage.resolveChest(companion).ifPresent(chest -> {
            sources.add(new Source(homeChest.orElseThrow(), chest));
            listed.add(homeChest.get());
        });
        for (WorkSiteMarkerBlockEntity storehouse : storehousesFor(companion, level)) {
            for (BlockPos pos : storehouse.storehouseContainerPositions(level, now)) {
                if (homeChest.isPresent() && AssignedStorage.isSameContainer(level, pos, homeChest.get())) {
                    continue;
                }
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

    public static Map<Item, Integer> counts(List<Source> sources) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (Source source : sources) {
            AssignedStorage.containerCounts(source.container()).forEach((item, count) -> counts.merge(item, count, Integer::sum));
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
        return beginWithdrawRoute(companion, level, visit, container -> AssignedStorage.hasItem(container, item));
    }

    public static boolean beginWithdrawRoute(CompanionEntity companion, ServerLevel level, ChestVisit visit, Predicate<Container> hasWhatIsNeeded) {
        Optional<Source> source = findSource(companion, level, hasWhatIsNeeded);
        source.ifPresent(found -> visit.beginRoute(List.of(found.pos())));
        return source.isPresent();
    }

    public static List<BlockPos> planWithdrawalRoute(List<Source> sources, Map<Item, Integer> needs) {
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
                int available = AssignedStorage.countItem(source.container(), need.getKey());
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

    public static Optional<BlockPos> depositTarget(CompanionEntity companion, ServerLevel level, Predicate<ItemStack> keepInCargo) {
        Optional<BlockPos> homeChest = AssignedStorage.resolveChest(companion).isPresent() ? companion.getHomeChestPos() : Optional.empty();
        List<ItemStack> outgoing = AssignedStorage.depositableCargo(companion, keepInCargo);
        if (outgoing.isEmpty()) {
            return homeChest;
        }
        long now = level.getGameTime();
        WorkSiteMarkerBlockEntity site = depositSite(companion, level);
        if (site != null) {
            Optional<BlockPos> siteChest = firstAccepting(level, site.siteContainerPositions(level, now), outgoing);
            if (siteChest.isPresent()) {
                return siteChest;
            }
        }
        for (WorkSiteMarkerBlockEntity storehouse : receivingStorehousesFor(companion, level)) {
            Optional<BlockPos> chest = firstAccepting(level, storehouse.storehouseContainerPositions(level, now), outgoing);
            if (chest.isPresent()) {
                return chest;
            }
        }
        return homeChest;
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

    public static boolean hasDepositTarget(CompanionEntity companion, ServerLevel level) {
        if (AssignedStorage.resolveChest(companion).isPresent()) {
            return true;
        }
        long now = level.getGameTime();
        WorkSiteMarkerBlockEntity site = depositSite(companion, level);
        if (site != null && !site.siteContainerPositions(level, now).isEmpty()) {
            return true;
        }
        for (WorkSiteMarkerBlockEntity storehouse : receivingStorehousesFor(companion, level)) {
            if (!storehouse.storehouseContainerPositions(level, now).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
