package com.dorosz.dropzone.client.growth;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.growth.network.GrowthDefinitionsSink;
import com.dorosz.dropzone.growth.network.GrowthStateSink;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = Dropzone.MODID, value = Dist.CLIENT)
public final class GrowthClientEvents {
    private GrowthClientEvents() {}

    @SubscribeEvent
    static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        GrowthDefinitionsSink.clear();
        GrowthStateSink.clear();
    }
}
