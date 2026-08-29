package com.dorosz.dropzone.client;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.client.debug.ClientPathDebugCache;
import com.dorosz.dropzone.client.gui.CompanionInventoryScreen;
import com.dorosz.dropzone.client.model.SpiderArmorModel;
import com.dorosz.dropzone.client.render.CompanionRenderer;
import com.dorosz.dropzone.client.render.SpiderCompanionRenderer;
import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.client.skin.SpiderTintTextureCache;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.inventory.ModMenuTypes;
import com.dorosz.dropzone.network.CompanionPathDebugSink;

import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = Dropzone.MODID, value = Dist.CLIENT)
public class DropzoneClientSetup {
    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(
                SpiderArmorModel.INNER_LAYER,
                () -> SpiderArmorModel.createLayer(new CubeDeformation(0.5F))
        );
        event.registerLayerDefinition(
                SpiderArmorModel.OUTER_LAYER,
                () -> SpiderArmorModel.createLayer(new CubeDeformation(1.0F))
        );
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        CompanionPathDebugSink.install(ClientPathDebugCache::handle, ClientPathDebugCache::clear);
        SkinLibrary.scan();
        event.registerEntityRenderer(ModEntityTypes.COMPANION.get(), CompanionRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.SPIDER_COMPANION.get(), SpiderCompanionRenderer::new);
    }

    @SubscribeEvent
    static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenuTypes.COMPANION_MENU.get(), CompanionInventoryScreen::new);
    }

    @SubscribeEvent
    static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> SpiderTintTextureCache.clear());
    }
}
