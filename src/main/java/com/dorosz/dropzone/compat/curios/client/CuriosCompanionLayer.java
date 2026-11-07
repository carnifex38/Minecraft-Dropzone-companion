package com.dorosz.dropzone.compat.curios.client;

import com.dorosz.dropzone.client.render.CompanionRenderer;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import top.theillusivec4.curios.client.render.CuriosLayer;

public final class CuriosCompanionLayer {
    private CuriosCompanionLayer() {}

    public static boolean install(EntityRenderersEvent.AddLayers event) {
        if (event.getRenderer(ModEntityTypes.COMPANION.get()) instanceof CompanionRenderer renderer) {
            renderer.addLayer(new CuriosLayer<>(renderer));
            return true;
        }
        return false;
    }
}
