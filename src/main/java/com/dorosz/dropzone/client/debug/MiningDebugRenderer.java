package com.dorosz.dropzone.client.debug;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class MiningDebugRenderer {
    private MiningDebugRenderer() {}

    private static final float BOX_ALPHA = 0.45F;

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();

        ClientMiningDebugCache.forEachActive((pos, stuck) -> {
            float red = stuck ? 1.0F : 0.0F;
            float green = stuck ? 0.0F : 1.0F;
            DebugRenderer.renderFilledUnitCube(poseStack, bufferSource, pos, red, green, 0.0F, BOX_ALPHA);
        });
        bufferSource.endBatch();

        ClientMiningDebugCache.forEachActive((pos, stuck) ->
                DebugRenderer.renderFloatingText(
                        poseStack, bufferSource, stuck ? "Mining target (stuck)" : "Mining target",
                        pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5,
                        stuck ? 0xFFFF5555 : 0xFF55FF55
                )
        );
        bufferSource.endBatch();
    }
}
