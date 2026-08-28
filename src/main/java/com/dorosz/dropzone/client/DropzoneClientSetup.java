package com.dorosz.dropzone.client;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.client.debug.ClientPathDebugCache;
import com.dorosz.dropzone.client.gui.CompanionInventoryScreen;
import com.dorosz.dropzone.client.gui.WorkSiteMarkerScreen;
import com.dorosz.dropzone.client.render.CompanionRenderer;
import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.inventory.ModMenuTypes;
import com.dorosz.dropzone.network.CompanionPathDebugSink;
import com.dorosz.dropzone.network.OpenWorkSiteMarkerSink;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = Dropzone.MODID, value = Dist.CLIENT)
public class DropzoneClientSetup {
    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        CompanionPathDebugSink.install(ClientPathDebugCache::handle, ClientPathDebugCache::clear);
        OpenWorkSiteMarkerSink.install(WorkSiteMarkerScreen::open);
        SkinLibrary.scan();
        event.registerEntityRenderer(ModEntityTypes.COMPANION.get(), CompanionRenderer::new);
    }

    @SubscribeEvent
    static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenuTypes.COMPANION_MENU.get(), CompanionInventoryScreen::new);
    }
}
