package com.dorosz.dropzone.profiling;

import com.dorosz.dropzone.Dropzone;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class ProfilingLifecycleListener {
    private ProfilingLifecycleListener() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!AiProfiler.isEnabled()) {
            return;
        }
        AiProfiler.endTick(event.getServer().getTickCount())
                .ifPresent(report -> report.lines().forEach(Dropzone.LOGGER::info));
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        AiProfiler.setEnabled(false);
    }
}
