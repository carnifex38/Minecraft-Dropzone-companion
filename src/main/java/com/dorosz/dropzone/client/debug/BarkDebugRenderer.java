package com.dorosz.dropzone.client.debug;

import com.dorosz.dropzone.entity.CompanionBody;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class BarkDebugRenderer {
    private BarkDebugRenderer() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();

        ClientBarkDebugCache.forEachActive((entityId, secondsUntilReady, chattinessPercent) -> {
            Entity entity = level.getEntity(entityId);
            if (entity == null) {
                return;
            }
            String text = secondsUntilReady <= 0
                    ? "Bark: READY (" + chattinessPercent + "% chance)"
                    : "Bark in: " + secondsUntilReady + "s (" + chattinessPercent + "% chance)";
            int color = secondsUntilReady <= 0 ? 0xFF55FF55 : 0xFFFFFF55;
            DebugRenderer.renderFloatingText(
                    poseStack, bufferSource, text,
                    entity.getX(), entity.getY() + CompanionBody.drawnHeightOf(entity) + 0.5, entity.getZ(),
                    color
            );
        });
        bufferSource.endBatch();
    }
}
