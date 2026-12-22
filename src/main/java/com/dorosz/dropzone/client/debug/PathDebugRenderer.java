package com.dorosz.dropzone.client.debug;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.debug.PathfindingRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class PathDebugRenderer {
    private PathDebugRenderer() {}

    private static final double WALKED_LINE_WIDTH = 4.0D;
    private static final double WALKED_LINE_HEIGHT = 0.5D;
    private static final float WALKED_LINE_RED = 1.0F;
    private static final float WALKED_LINE_GREEN = 0.15F;
    private static final float WALKED_LINE_BLUE = 0.15F;
    private static final float WALKED_LINE_ALPHA = 0.9F;

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
        Vec3 camPos = event.getCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        ClientPathDebugCache.forEachActive((entityId, path, maxNodeDistance) -> {
            PathfindingRenderer.renderPath(
                    poseStack, bufferSource, path, maxNodeDistance, true, true, camPos.x, camPos.y, camPos.z
            );
            Entity walker = level == null ? null : level.getEntity(entityId);
            if (walker != null && !path.isDone()) {
                drawTheLineBeingWalked(poseStack, bufferSource, walker.getPosition(partialTick), path, camPos);
            }
        });

        bufferSource.endBatch();
    }

    private static void drawTheLineBeingWalked(
            PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Vec3 walker, Path path, Vec3 camPos
    ) {
        Node aim = path.getNextNode();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.debugLineStrip(WALKED_LINE_WIDTH));
        PoseStack.Pose pose = poseStack.last();
        consumer.addVertex(pose, (float) (walker.x - camPos.x), (float) (walker.y + WALKED_LINE_HEIGHT - camPos.y), (float) (walker.z - camPos.z))
                .setColor(WALKED_LINE_RED, WALKED_LINE_GREEN, WALKED_LINE_BLUE, WALKED_LINE_ALPHA);
        consumer.addVertex(pose, (float) (aim.x + 0.5D - camPos.x), (float) (aim.y + WALKED_LINE_HEIGHT - camPos.y), (float) (aim.z + 0.5D - camPos.z))
                .setColor(WALKED_LINE_RED, WALKED_LINE_GREEN, WALKED_LINE_BLUE, WALKED_LINE_ALPHA);
        bufferSource.endBatch(RenderType.debugLineStrip(WALKED_LINE_WIDTH));
    }
}
