package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

public final class SiteStorageGeometry {
    private SiteStorageGeometry() {}

    public static final int RADIUS = 4;
    public static final int BELOW = 1;
    public static final int ABOVE = 2;

    private static final int CROP_ROWS_ABOVE_FARMLAND = 1;
    private static final int STOREHOUSE_HORIZONTAL_SPAN =
            Math.max(WorkSiteMarkerBlockEntity.MAX_STOREHOUSE_WIDTH, WorkSiteMarkerBlockEntity.MAX_STOREHOUSE_LENGTH) / 2;
    private static final int STOREHOUSE_MARKER_SEARCH_MARGIN = STOREHOUSE_HORIZONTAL_SPAN + 1;
    private static final Comparator<BlockPos> ROW_BY_ROW_ORDER = Comparator.<BlockPos>comparingInt(BlockPos::getZ)
            .thenComparingInt(BlockPos::getY)
            .thenComparingInt(BlockPos::getX);

    public static TunnelGeometry.Bounds markerBounds(WorkSiteMarkerBlockEntity site) {
        BlockPos center = site.getBlockPos();
        return TunnelGeometry.Bounds.of(center.offset(-RADIUS, -BELOW, -RADIUS), center.offset(RADIUS, ABOVE, RADIUS));
    }

    public static Optional<TunnelGeometry.Bounds> workArea(WorkSiteMarkerBlockEntity site) {
        if (site.isStorehouse()) {
            return Optional.empty();
        }
        return switch (site.category()) {
            case FARMING -> Optional.of(FieldGeometry.previewBounds(site).expandedBy(0, 0, CROP_ROWS_ABOVE_FARMLAND));
            case WOOD_CUTTING -> Optional.of(GroveGeometry.previewBounds(site));
            case HUSBANDRY -> Optional.of(HusbandryGeometry.previewBounds(site));
            case CRAFTING -> Optional.of(WorkshopGeometry.previewBounds(site));
            case COOKING, SMELTING -> Optional.of(FurnaceSiteGeometry.previewBounds(site));
            case MINING -> Optional.of(switch (site.miningTask()) {
                case TUNNEL -> TunnelGeometry.compute(site);
                case BRANCH -> BranchGeometry.enclosingBounds(site);
                case QUARRY -> QuarryGeometry.bounds(site);
            });
            default -> Optional.empty();
        };
    }

    public static List<TunnelGeometry.Bounds> reach(WorkSiteMarkerBlockEntity site) {
        return reach(markerBounds(site), areaReach(site));
    }

    public static List<BlockPos> containerPositions(Level level, WorkSiteMarkerBlockEntity site) {
        TunnelGeometry.Bounds marker = markerBounds(site);
        Optional<TunnelGeometry.Bounds> area = areaReach(site);
        List<TunnelGeometry.Bounds> reach = reach(marker, area);
        TunnelGeometry.Bounds scanned = area.isPresent()
                ? marker.enclosing(area.get()).expandedBy(STOREHOUSE_MARKER_SEARCH_MARGIN, 0, 0)
                : marker;

        Set<Chest> storage = new LinkedHashSet<>();
        List<TunnelGeometry.Bounds> storehouses = new ArrayList<>();
        forEachLoadedChunk(level, scanned, chunk -> collect(level, chunk, reach, storage, storehouses));
        return ordered(site.getBlockPos(), marker, storage, storehouses);
    }

    private static Optional<TunnelGeometry.Bounds> areaReach(WorkSiteMarkerBlockEntity site) {
        return workArea(site).map(area -> area.expandedBy(RADIUS, BELOW, ABOVE));
    }

    private static List<TunnelGeometry.Bounds> reach(TunnelGeometry.Bounds marker, Optional<TunnelGeometry.Bounds> area) {
        if (area.isEmpty()) {
            return List.of(marker);
        }
        return area.get().contains(marker) ? List.of(area.get()) : List.of(marker, area.get());
    }

    private static void forEachLoadedChunk(Level level, TunnelGeometry.Bounds region, Consumer<LevelChunk> action) {
        int minChunkX = SectionPos.blockToSectionCoord(region.min().getX());
        int maxChunkX = SectionPos.blockToSectionCoord(region.max().getX());
        int minChunkZ = SectionPos.blockToSectionCoord(region.min().getZ());
        int maxChunkZ = SectionPos.blockToSectionCoord(region.max().getZ());
        for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
            for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk != null) {
                    action.accept(chunk);
                }
            }
        }
    }

    private static void collect(
            Level level, LevelChunk chunk, List<TunnelGeometry.Bounds> reach, Set<Chest> storage, List<TunnelGeometry.Bounds> storehouses
    ) {
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            if (blockEntity.isRemoved()) {
                continue;
            }
            if (blockEntity instanceof WorkSiteMarkerBlockEntity marker) {
                if (marker.isStorehouse()) {
                    storehouses.add(StorehouseGeometry.bounds(marker));
                }
                continue;
            }
            BlockPos pos = blockEntity.getBlockPos();
            BlockState state = chunk.getBlockState(pos);
            if (!StorehouseGeometry.isStorageBlock(state)) {
                continue;
            }
            Chest chest = chestOf(pos, state);
            if (reach.stream().noneMatch(chest::within)) {
                continue;
            }
            if (StorehouseGeometry.isSecondaryChestHalf(state) && !StorehouseGeometry.isLoadedLeftHalf(level, chest.listed(), state)) {
                continue;
            }
            storage.add(chest);
        }
    }

    private static Chest chestOf(BlockPos pos, BlockState state) {
        if (!StorehouseGeometry.isDoubleChestHalf(state)) {
            return new Chest(pos, pos);
        }
        BlockPos partner = StorehouseGeometry.otherHalf(pos, state);
        return StorehouseGeometry.isSecondaryChestHalf(state) ? new Chest(partner, pos) : new Chest(pos, partner);
    }

    private static List<BlockPos> ordered(
            BlockPos center, TunnelGeometry.Bounds marker, Set<Chest> storage, List<TunnelGeometry.Bounds> storehouses
    ) {
        List<BlockPos> inMarkerBox = new ArrayList<>();
        List<BlockPos> inAreaReach = new ArrayList<>();
        for (Chest chest : storage) {
            if (chest.within(marker)) {
                inMarkerBox.add(chest.listed());
            } else if (storehouses.stream().noneMatch(chest::within)) {
                inAreaReach.add(chest.listed());
            }
        }
        inMarkerBox.sort(ROW_BY_ROW_ORDER);
        inAreaReach.sort(Comparator.comparingDouble((BlockPos pos) -> pos.distSqr(center)).thenComparing(ROW_BY_ROW_ORDER));
        inMarkerBox.addAll(inAreaReach);
        return inMarkerBox;
    }

    private record Chest(BlockPos listed, BlockPos other) {
        boolean within(TunnelGeometry.Bounds box) {
            return box.contains(this.listed) || box.contains(this.other);
        }
    }
}
