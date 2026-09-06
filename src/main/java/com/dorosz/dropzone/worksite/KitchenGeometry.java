package com.dorosz.dropzone.worksite;

import java.util.Optional;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;

public final class KitchenGeometry {
    private KitchenGeometry() {}

    public static final int RADIUS = 3;
    public static final int VERTICAL_SPAN = 2;
    public static final int OUTPUT_SLOT = 2;
    private static final int SMOKER_BURN_DIVISOR = 2;

    public record Stations(@Nullable BlockPos smoker, @Nullable BlockPos furnace, @Nullable BlockPos craftingTable) {
        public Optional<BlockPos> cookingStation() {
            return Optional.ofNullable(this.smoker != null ? this.smoker : this.furnace);
        }

        public boolean hasCookingStation() {
            return this.smoker != null || this.furnace != null;
        }

        public Optional<BlockPos> stationWithOutput(Level level) {
            for (BlockPos station : new BlockPos[] {this.smoker, this.furnace}) {
                if (station != null && level.getBlockEntity(station) instanceof Container container && !container.getItem(OUTPUT_SLOT).isEmpty()) {
                    return Optional.of(station);
                }
            }
            return Optional.empty();
        }
    }

    public static TunnelGeometry.Bounds previewBounds(WorkSiteMarkerBlockEntity site) {
        BlockPos center = site.getBlockPos();
        return TunnelGeometry.Bounds.of(
                center.offset(-RADIUS, -VERTICAL_SPAN, -RADIUS),
                center.offset(RADIUS, VERTICAL_SPAN, RADIUS)
        );
    }

    public static Stations findStations(Level level, WorkSiteMarkerBlockEntity site) {
        BlockPos center = site.getBlockPos();
        BlockPos smoker = null;
        BlockPos furnace = null;
        BlockPos table = null;
        double smokerDistSqr = Double.MAX_VALUE;
        double furnaceDistSqr = Double.MAX_VALUE;
        double tableDistSqr = Double.MAX_VALUE;
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dy = -VERTICAL_SPAN; dy <= VERTICAL_SPAN; dy++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.isAreaLoaded(pos, 0)) {
                        continue;
                    }
                    double distSqr = pos.distSqr(center);
                    if (level.getBlockState(pos).is(Blocks.CRAFTING_TABLE)) {
                        if (distSqr < tableDistSqr) {
                            table = pos.immutable();
                            tableDistSqr = distSqr;
                        }
                        continue;
                    }
                    BlockEntity blockEntity = level.getBlockEntity(pos);
                    if (blockEntity instanceof SmokerBlockEntity && distSqr < smokerDistSqr) {
                        smoker = pos.immutable();
                        smokerDistSqr = distSqr;
                    } else if (blockEntity instanceof FurnaceBlockEntity && distSqr < furnaceDistSqr) {
                        furnace = pos.immutable();
                        furnaceDistSqr = distSqr;
                    }
                }
            }
        }
        return new Stations(smoker, furnace, table);
    }

    public static boolean isSmoker(Level level, BlockPos pos) {
        return level.isAreaLoaded(pos, 0) && level.getBlockEntity(pos) instanceof SmokerBlockEntity;
    }

    public static boolean isCookingStation(Level level, BlockPos pos) {
        if (!level.isAreaLoaded(pos, 0)) {
            return false;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return blockEntity instanceof SmokerBlockEntity || blockEntity instanceof FurnaceBlockEntity;
    }

    @Nullable
    public static RecipeType<?> recipeTypeAt(Level level, BlockPos pos) {
        if (!level.isAreaLoaded(pos, 0)) {
            return null;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof SmokerBlockEntity) {
            return RecipeType.SMOKING;
        }
        if (blockEntity instanceof FurnaceBlockEntity) {
            return RecipeType.SMELTING;
        }
        return null;
    }

    public static int burnTicksPerUnit(ItemStack fuel, RecipeType<?> stationType, boolean smoker) {
        int burn = fuel.getBurnTime(stationType);
        return smoker ? burn / SMOKER_BURN_DIVISOR : burn;
    }
}
