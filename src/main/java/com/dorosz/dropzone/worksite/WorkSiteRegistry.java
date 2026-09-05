package com.dorosz.dropzone.worksite;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class WorkSiteRegistry {
    private WorkSiteRegistry() {}

    private static final Map<ResourceKey<Level>, Set<BlockPos>> SITES_BY_DIMENSION = new ConcurrentHashMap<>();

    public static void register(ResourceKey<Level> dimension, BlockPos pos) {
        SITES_BY_DIMENSION.computeIfAbsent(dimension, key -> ConcurrentHashMap.newKeySet()).add(pos.immutable());
    }

    public static void unregister(ResourceKey<Level> dimension, BlockPos pos) {
        Set<BlockPos> sites = SITES_BY_DIMENSION.get(dimension);
        if (sites != null) {
            sites.remove(pos);
        }
    }

    public static Set<BlockPos> sitesIn(ResourceKey<Level> dimension) {
        Set<BlockPos> sites = SITES_BY_DIMENSION.get(dimension);
        return sites == null ? Set.of() : Collections.unmodifiableSet(sites);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SITES_BY_DIMENSION.clear();
    }
}
