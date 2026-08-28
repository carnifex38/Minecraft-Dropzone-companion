package com.dorosz.dropzone.client;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.client.debug.ClientPathDebugCache;
import com.dorosz.dropzone.client.debug.HomeRadiusDebugRenderer;
import com.dorosz.dropzone.client.debug.PathDebugRenderer;
import com.dorosz.dropzone.client.gui.CompanionInventoryScreen;
import com.dorosz.dropzone.client.render.CompanionRenderer;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.inventory.ModMenuTypes;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = Dropzone.MODID, value = Dist.CLIENT)
public class DropzoneClient {

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntityTypes.COMPANION.get(), CompanionRenderer::new);
    }

    @SubscribeEvent
    static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenuTypes.COMPANION_MENU.get(), CompanionInventoryScreen::new);
    }

    @SubscribeEvent
    static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                CompanionPathDebugPayload.TYPE,
                CompanionPathDebugPayload.STREAM_CODEC,
                (payload, context) -> ClientPathDebugCache.handle(payload)
        );
    }

    @SubscribeEvent
    static void onRenderLevelStage(RenderLevelStageEvent event) {
        PathDebugRenderer.onRenderLevelStage(event);
        HomeRadiusDebugRenderer.onRenderLevelStage(event);
    }
}
