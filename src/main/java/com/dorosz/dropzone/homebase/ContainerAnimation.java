package com.dorosz.dropzone.homebase;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ContainerAnimation {
    private ContainerAnimation() {}

    public static final int LID_HOLD_TICKS = 10;

    public static void open(Level level, BlockPos pos) {
        setOpen(level, pos, true);
    }

    public static void close(Level level, BlockPos pos) {
        setOpen(level, pos, false);
    }

    private static void setOpen(Level level, BlockPos pos, boolean open) {
        if (level.isClientSide) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity) {
            level.blockEvent(pos, state.getBlock(), 1, open ? 1 : 0);
            level.playSound(null, pos, open ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, 1.0F);
        } else if (level.getBlockEntity(pos) instanceof BarrelBlockEntity) {
            level.setBlock(pos, state.setValue(BarrelBlock.OPEN, open), 3);
            level.playSound(null, pos, open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5F, 1.0F);
        }
        // Any other assigned container type (shulker box, a modded block entity) has no known lid
        // convention here and is silently skipped - the deposit/withdraw itself is unaffected either way.
    }
}
