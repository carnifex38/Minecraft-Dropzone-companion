package com.dorosz.dropzone.sparring;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class SparringBellRegistry {
    private SparringBellRegistry() {}

    private static final Map<ResourceKey<Level>, Set<BlockPos>> BELLS_BY_DIMENSION = new ConcurrentHashMap<>();

    public static void register(ResourceKey<Level> dimension, BlockPos pos) {
        BELLS_BY_DIMENSION.computeIfAbsent(dimension, key -> ConcurrentHashMap.newKeySet()).add(pos.immutable());
    }

    public static void unregister(ResourceKey<Level> dimension, BlockPos pos) {
        Set<BlockPos> bells = BELLS_BY_DIMENSION.get(dimension);
        if (bells != null) {
            bells.remove(pos);
        }
    }

    public static Set<BlockPos> bellsIn(ResourceKey<Level> dimension) {
        Set<BlockPos> bells = BELLS_BY_DIMENSION.get(dimension);
        return bells == null ? Set.of() : Collections.unmodifiableSet(bells);
    }

    public static Optional<SparringBellBlockEntity> nearestBell(ServerLevel level, BlockPos from, int reach) {
        SparringBellBlockEntity nearest = null;
        double nearestDistance = (double) reach * reach;
        for (BlockPos bell : bellsIn(level.dimension())) {
            double distance = bell.distSqr(from);
            if (distance <= nearestDistance && level.isLoaded(bell) && level.getBlockEntity(bell) instanceof SparringBellBlockEntity board) {
                nearest = board;
                nearestDistance = distance;
            }
        }
        return Optional.ofNullable(nearest);
    }

    static boolean anotherBellLinks(ServerLevel level, BlockPos bell, BlockPos pad) {
        for (BlockPos other : bellsIn(level.dimension())) {
            if (!other.equals(bell) && level.isLoaded(other) && level.getBlockEntity(other) instanceof SparringBellBlockEntity board && board.linksPad(pad)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isNearestBell(ResourceKey<Level> dimension, BlockPos bell, BlockPos pad) {
        double own = bell.distSqr(pad);
        for (BlockPos other : bellsIn(dimension)) {
            if (other.equals(bell)) {
                continue;
            }
            double distance = other.distSqr(pad);
            if (distance < own || (distance == own && other.compareTo(bell) < 0)) {
                return false;
            }
        }
        return true;
    }

    public static void relinkBellsNear(ServerLevel level, BlockPos changed) {
        double reach = 2.0D * SparringRules.BELL_RADIUS + SparringArena.FURTHEST_CENTRE_FROM_THE_BELL + 1.0D;
        for (BlockPos bell : bellsIn(level.dimension())) {
            if (bell.distSqr(changed) <= reach * reach
                    && level.isLoaded(bell)
                    && level.getBlockEntity(bell) instanceof SparringBellBlockEntity board) {
                board.relinkPads();
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        BELLS_BY_DIMENSION.clear();
    }
}
