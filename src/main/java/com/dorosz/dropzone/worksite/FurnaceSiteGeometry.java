package com.dorosz.dropzone.worksite;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class FurnaceSiteGeometry {
    private FurnaceSiteGeometry() {}

    public static final int RADIUS = 3;
    public static final int VERTICAL_SPAN = 2;
    public static final int INPUT_SLOT = 0;
    public static final int FUEL_SLOT = 1;
    public static final int OUTPUT_SLOT = 2;

    public record Stations(List<StationKind> order, Map<StationKind, BlockPos> positions, @Nullable BlockPos craftingTable) {
        public static Stations none(List<StationKind> order) {
            return new Stations(order, Map.of(), null);
        }

        @Nullable
        public BlockPos position(StationKind kind) {
            return this.positions.get(kind);
        }

        public boolean has(StationKind kind) {
            return this.positions.containsKey(kind);
        }

        public boolean hasProcessingStation() {
            for (StationKind kind : this.order) {
                if (this.positions.containsKey(kind)) {
                    return true;
                }
            }
            return false;
        }

        public Optional<BlockPos> preferredStation() {
            for (StationKind kind : this.order) {
                BlockPos pos = this.positions.get(kind);
                if (pos != null) {
                    return Optional.of(pos);
                }
            }
            return Optional.empty();
        }

        public Optional<BlockPos> stationNeedingCollection(Level level) {
            for (StationKind kind : this.order) {
                BlockPos pos = this.positions.get(kind);
                if (pos != null && level.getBlockEntity(pos) instanceof Container container && needsCollection(container, kind)) {
                    return Optional.of(pos);
                }
            }
            return Optional.empty();
        }
    }

    public static boolean needsCollection(Container station, StationKind kind) {
        return !station.getItem(OUTPUT_SLOT).isEmpty() || holdsSpentFuelContainer(station, kind);
    }

    public static boolean holdsSpentFuelContainer(Container station, StationKind kind) {
        return !station.getItem(FUEL_SLOT).isEmpty() && !kind.isFuel(station.getItem(FUEL_SLOT));
    }

    public static TunnelGeometry.Bounds previewBounds(WorkSiteMarkerBlockEntity site) {
        BlockPos center = site.getBlockPos();
        return TunnelGeometry.Bounds.of(
                center.offset(-RADIUS, -VERTICAL_SPAN, -RADIUS),
                center.offset(RADIUS, VERTICAL_SPAN, RADIUS)
        );
    }

    public static Stations findStations(Level level, WorkSiteMarkerBlockEntity site, List<StationKind> order, boolean withCraftingTable) {
        BlockPos center = site.getBlockPos();
        Map<StationKind, BlockPos> positions = new EnumMap<>(StationKind.class);
        Map<StationKind, Double> distances = new EnumMap<>(StationKind.class);
        BlockPos table = null;
        double tableDistSqr = Double.MAX_VALUE;
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dy = -VERTICAL_SPAN; dy <= VERTICAL_SPAN; dy++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.isAreaLoaded(pos, 0)) {
                        continue;
                    }
                    double distSqr = pos.distSqr(center);
                    if (withCraftingTable && level.getBlockState(pos).is(Blocks.CRAFTING_TABLE)) {
                        if (distSqr < tableDistSqr) {
                            table = pos.immutable();
                            tableDistSqr = distSqr;
                        }
                        continue;
                    }
                    BlockEntity blockEntity = level.getBlockEntity(pos);
                    if (blockEntity == null) {
                        continue;
                    }
                    for (StationKind kind : order) {
                        if (kind.matches(blockEntity) && distSqr < distances.getOrDefault(kind, Double.MAX_VALUE)) {
                            positions.put(kind, pos.immutable());
                            distances.put(kind, distSqr);
                        }
                    }
                }
            }
        }
        return new Stations(order, Map.copyOf(positions), table);
    }

    @Nullable
    public static StationKind kindAt(Level level, BlockPos pos, List<StationKind> order) {
        StationKind kind = StationKind.at(level, pos).orElse(null);
        return kind != null && order.contains(kind) ? kind : null;
    }
}
