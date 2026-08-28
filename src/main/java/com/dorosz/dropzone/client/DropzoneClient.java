package com.dorosz.dropzone.client;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.client.debug.HomeRadiusDebugRenderer;
import com.dorosz.dropzone.client.debug.PathDebugRenderer;
import com.dorosz.dropzone.client.gui.CompanionScreen;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Dropzone.MODID, value = Dist.CLIENT)
public class DropzoneClient {

    @SubscribeEvent
    static void onRenderLevelStage(RenderLevelStageEvent event) {
        PathDebugRenderer.onRenderLevelStage(event);
        HomeRadiusDebugRenderer.onRenderLevelStage(event);
    }

    @SubscribeEvent
    static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!event.getEntity().level().isClientSide()
                || !event.getItemStack().isEmpty()
                || !(event.getTarget() instanceof CompanionEntity companion)
                || !companion.isTame()
                || !companion.isOwnedBy(event.getEntity())) {
            return;
        }
        CompanionScreen.open(companion);
    }
}
