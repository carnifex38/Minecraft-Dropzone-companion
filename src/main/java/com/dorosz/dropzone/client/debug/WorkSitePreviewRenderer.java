package com.dorosz.dropzone.client.debug;

import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.worksite.TunnelGeometry;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class WorkSitePreviewRenderer {
    private WorkSitePreviewRenderer() {}

    private static final float RED = 0.2F;
    private static final float GREEN = 0.8F;
    private static final float BLUE = 1.0F;
    private static final float ALPHA = 0.6F;

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();

        for (BlockPos pos : WorkSitePreviewState.visiblePositions()) {
            if (!(level.getBlockEntity(pos) instanceof WorkSiteMarkerBlockEntity site)
                    || site.category() != WorkJob.MINING
                    || site.miningTask() != WorkSiteJobType.TUNNEL) {
                continue;
            }
            TunnelGeometry.Bounds bounds = TunnelGeometry.compute(site);
            DebugRenderer.renderFilledBox(
                    poseStack, bufferSource, bounds.min(), bounds.max().offset(1, 1, 1), RED, GREEN, BLUE, ALPHA
            );
        }
        bufferSource.endBatch();
    }
}
