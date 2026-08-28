package com.dorosz.dropzone.client.debug;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.debug.PathfindingRenderer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class PathDebugRenderer {
    private PathDebugRenderer() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
        Vec3 camPos = event.getCamera().getPosition();

        ClientPathDebugCache.forEachActive((path, maxNodeDistance) ->
                PathfindingRenderer.renderPath(
                        poseStack, bufferSource, path, maxNodeDistance, true, true, camPos.x, camPos.y, camPos.z
                )
        );

        bufferSource.endBatch();
    }
}
