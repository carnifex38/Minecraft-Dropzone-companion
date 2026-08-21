package com.dorosz.dropzone.client.debug;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.debug.PathfindingRenderer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws whatever paths ClientPathDebugCache currently holds, reusing vanilla's own
 * PathfindingRenderer.renderPath(...) - real Mojang code (color-graded line strip, waypoint
 * boxes, node type/cost-malus labels). That renderer is fully functional; it's simply never
 * invoked anywhere in the shipped client (DebugPackets.sendPathFindingPacket is stubbed empty
 * in release builds, and DebugRenderer's own per-frame dispatch never calls
 * pathfindingRenderer.render() either), so nothing needs to be worked around here - we're just
 * supplying the missing "call it every frame" wiring vanilla never shipped.
 */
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
