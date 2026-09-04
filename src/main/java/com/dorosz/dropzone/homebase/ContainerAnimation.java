package com.dorosz.dropzone.homebase;

import java.util.HashMap;
import java.util.Map;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class ContainerAnimation {
    private ContainerAnimation() {}

    public static final int LID_HOLD_TICKS = 10;

    private record VisitKey(ResourceKey<Level> dimension, BlockPos pos) {}

    private static final Map<VisitKey, Integer> openVisitors = new HashMap<>();

    public static void open(Level level, BlockPos pos) {
        if (level.isClientSide) {
            return;
        }
        VisitKey key = new VisitKey(level.dimension(), pos.immutable());
        if (openVisitors.merge(key, 1, Integer::sum) == 1) {
            setOpen(level, pos, true);
        }
    }

    public static void close(Level level, BlockPos pos) {
        if (level.isClientSide) {
            return;
        }
        VisitKey key = new VisitKey(level.dimension(), pos.immutable());
        if (openVisitors.computeIfPresent(key, (k, count) -> count > 1 ? count - 1 : null) == null) {
            setOpen(level, pos, false);
        }
    }

    public static boolean isHeldOpen(Level level, BlockPos pos) {
        return openVisitors.containsKey(new VisitKey(level.dimension(), pos.immutable()));
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        openVisitors.clear();
    }

    private static void setOpen(Level level, BlockPos pos, boolean open) {
        BlockState state = level.getBlockState(pos);
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity) {
            level.blockEvent(pos, state.getBlock(), 1, open ? 1 : 0);
            level.playSound(null, pos, open ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, 1.0F);
        } else if (level.getBlockEntity(pos) instanceof BarrelBlockEntity) {
            level.setBlock(pos, state.setValue(BarrelBlock.OPEN, open), 3);
            level.playSound(null, pos, open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5F, 1.0F);
        }
    }
}
