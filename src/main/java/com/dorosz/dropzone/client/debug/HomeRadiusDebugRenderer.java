package com.dorosz.dropzone.client.debug;

import java.util.Optional;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class HomeRadiusDebugRenderer {
    private HomeRadiusDebugRenderer() {}

    private static final int SEGMENTS = 48;
    private static final double LINE_WIDTH = 3.0;
    private static final float RED = 1.0F;
    private static final float GREEN = 0.85F;
    private static final float BLUE = 0.2F;
    private static final float ALPHA = 0.8F;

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
        Vec3 camPos = event.getCamera().getPosition();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.debugLineStrip(LINE_WIDTH));

        for (int companionEntityId : HomeRadiusDebugState.visibleIds()) {
            Entity entity = level.getEntity(companionEntityId);
            if (!(entity instanceof CompanionEntity companion)) {
                continue;
            }
            Optional<BlockPos> homePos = companion.getHomePos();
            if (homePos.isEmpty()) {
                continue;
            }
            drawCircle(poseStack, consumer, homePos.get(), companion.getHomeRadius(), camPos);
        }

        bufferSource.endBatch();
    }

    private static void drawCircle(PoseStack poseStack, VertexConsumer consumer, BlockPos center, int radius, Vec3 camPos) {
        PoseStack.Pose pose = poseStack.last();
        double centerX = center.getX() + 0.5D - camPos.x;
        double centerY = center.getY() + 0.5D - camPos.y;
        double centerZ = center.getZ() + 0.5D - camPos.z;

        for (int i = 0; i <= SEGMENTS; i++) {
            float angle = (float) (2.0 * Math.PI * i / SEGMENTS);
            double x = centerX + radius * Mth.cos(angle);
            double z = centerZ + radius * Mth.sin(angle);
            consumer.addVertex(pose, (float) x, (float) centerY, (float) z).setColor(RED, GREEN, BLUE, ALPHA);
        }
    }
}
