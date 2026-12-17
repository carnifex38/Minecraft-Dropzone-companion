package com.dorosz.dropzone.client.wheel;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = Dropzone.MODID, value = Dist.CLIENT)
public final class PartyWheelEvents {
    private static final ResourceLocation LAYER_ID = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "party_wheel");

    private PartyWheelEvents() {
    }

    @SubscribeEvent
    static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(LAYER_ID, PartyWheelPainter::render);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Pre event) {
        PartyWheelController.get().onClientTick();
    }

    @SubscribeEvent
    static void onCalculatePlayerTurn(CalculatePlayerTurnEvent event) {
        PartyWheelController.get().onTurn(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onMouseScrolling(InputEvent.MouseScrollingEvent event) {
        PartyWheelController.get().onScroll(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onMouseButton(InputEvent.MouseButton.Pre event) {
        PartyWheelController.get().onMouseButton(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        PartyWheelController.get().onInteraction(event);
    }

    @SubscribeEvent
    static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        if (VanillaGuiLayers.CROSSHAIR.equals(event.getName()) && PartyWheelController.get().isOpen()) {
            event.setCanceled(true);
        }
    }
}
