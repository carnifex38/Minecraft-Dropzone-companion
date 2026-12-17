package com.dorosz.dropzone.worksite;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TorchflowerCropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public enum FieldCropKind {
    GRAIN,
    TORCHFLOWER,
    PITCHER_PLANT,
    STEM,
    BERRY_BUSH,
    NETHER_WART;

    @Nullable
    public static FieldCropKind of(Block block) {
        if (block instanceof TorchflowerCropBlock) {
            return TORCHFLOWER;
        }
        if (block instanceof CropBlock) {
            return GRAIN;
        }
        if (block instanceof PitcherCropBlock) {
            return PITCHER_PLANT;
        }
        if (block instanceof StemBlock) {
            return STEM;
        }
        if (block instanceof SweetBerryBushBlock) {
            return BERRY_BUSH;
        }
        if (block instanceof NetherWartBlock) {
            return NETHER_WART;
        }
        return null;
    }

    public static boolean isSupported(Block block) {
        return of(block) != null;
    }

    public static boolean isTorchflowerBloom(BlockState state) {
        return state.is(Blocks.TORCHFLOWER);
    }

    public static Item seedItem(Block block, LevelReader level) {
        return block.getCloneItemStack(level, BlockPos.ZERO, block.defaultBlockState()).getItem();
    }

    public boolean acceptsGround(BlockState ground) {
        return this == NETHER_WART ? ground.is(Blocks.SOUL_SAND) : ground.is(Blocks.FARMLAND);
    }

    public boolean needsTilledGround() {
        return this != NETHER_WART;
    }

    public boolean isRipe(BlockState state) {
        return switch (this) {
            case GRAIN -> state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
            case PITCHER_PLANT -> state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER
                    && state.getValue(PitcherCropBlock.AGE) >= PitcherCropBlock.MAX_AGE;
            case BERRY_BUSH -> state.getValue(SweetBerryBushBlock.AGE) >= SweetBerryBushBlock.MAX_AGE;
            case NETHER_WART -> state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
            case TORCHFLOWER, STEM -> false;
        };
    }
}
