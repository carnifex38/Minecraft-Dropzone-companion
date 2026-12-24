package com.dorosz.dropzone.worksite;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class OutdatedMarkerLooks {
    private OutdatedMarkerLooks() {}

    private static final Queue<GlobalPos> MARKERS_LOADED_WITH_ANOTHER_LOOK = new ConcurrentLinkedQueue<>();

    static void correctAfterLoading(ServerLevel level, BlockPos pos) {
        MARKERS_LOADED_WITH_ANOTHER_LOOK.add(GlobalPos.of(level.dimension(), pos.immutable()));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (GlobalPos marker = MARKERS_LOADED_WITH_ANOTHER_LOOK.poll(); marker != null; marker = MARKERS_LOADED_WITH_ANOTHER_LOOK.poll()) {
            ServerLevel level = event.getServer().getLevel(marker.dimension());
            if (level != null && level.isLoaded(marker.pos()) && level.getBlockEntity(marker.pos()) instanceof WorkSiteMarkerBlockEntity site) {
                site.showLookOfCurrentJob();
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        MARKERS_LOADED_WITH_ANOTHER_LOOK.clear();
    }
}
