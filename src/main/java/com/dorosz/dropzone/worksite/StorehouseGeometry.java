package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

public final class StorehouseGeometry {
    private StorehouseGeometry() {}

    public static TunnelGeometry.Bounds bounds(WorkSiteMarkerBlockEntity site) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = site.getBlockPos();
        int leftSpan = site.storehouseWidth() / 2;
        int rightSpan = site.storehouseWidth() - 1 - leftSpan;
        int backSpan = site.storehouseLength() / 2;
        int frontSpan = site.storehouseLength() - 1 - backSpan;
        BlockPos corner1 = origin.relative(forward, -backSpan).relative(side, -leftSpan).below();
        BlockPos corner2 = origin.relative(forward, frontSpan).relative(side, rightSpan).above(site.storehouseHeight() - 1);
        return TunnelGeometry.Bounds.of(corner1, corner2);
    }

    public static List<BlockPos> containerPositions(Level level, WorkSiteMarkerBlockEntity site) {
        TunnelGeometry.Bounds bounds = bounds(site);
        List<BlockPos> positions = new ArrayList<>();
        List<BlockPos> leftHalvesBeyondTheBox = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(bounds.min(), bounds.max())) {
            if (!level.isAreaLoaded(pos, 0)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!isStorageBlock(state)) {
                continue;
            }
            if (!isSecondaryChestHalf(state)) {
                positions.add(pos.immutable());
                continue;
            }
            BlockPos leftHalf = otherHalf(pos, state);
            if (!bounds.contains(leftHalf) && isLoadedLeftHalf(level, leftHalf, state)) {
                leftHalvesBeyondTheBox.add(leftHalf);
            }
        }
        positions.addAll(leftHalvesBeyondTheBox);
        return positions;
    }

    public static boolean isStorageBlock(BlockState state) {
        return state.getBlock() instanceof ChestBlock || state.is(Blocks.BARREL);
    }

    public static boolean isSecondaryChestHalf(BlockState state) {
        return state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) == ChestType.RIGHT;
    }

    public static boolean isDoubleChestHalf(BlockState state) {
        return state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE;
    }

    public static BlockPos otherHalf(BlockPos pos, BlockState doubleChestHalf) {
        return pos.relative(ChestBlock.getConnectedDirection(doubleChestHalf)).immutable();
    }

    public static boolean isLoadedLeftHalf(Level level, BlockPos pos, BlockState rightHalf) {
        if (!level.isAreaLoaded(pos, 0)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.is(rightHalf.getBlock()) && state.getValue(ChestBlock.TYPE) == ChestType.LEFT;
    }
}
