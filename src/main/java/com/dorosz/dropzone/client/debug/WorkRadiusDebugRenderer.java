package com.dorosz.dropzone.client.debug;

import java.util.Optional;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class WorkRadiusDebugRenderer {
    private WorkRadiusDebugRenderer() {}

    private static final float RED = 0.3F;
    private static final float GREEN = 0.85F;
    private static final float BLUE = 1.0F;
    private static final float ALPHA = 0.8F;

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        Vec3 camPos = event.getCamera().getPosition();

        VertexConsumer lineConsumer = bufferSource.getBuffer(RenderType.debugLineStrip(RadiusCircleRenderer.LINE_WIDTH));
        for (int companionEntityId : WorkRadiusDebugState.visibleIds()) {
            Entity entity = level.getEntity(companionEntityId);
            if (!(entity instanceof CompanionEntity companion)) {
                continue;
            }
            Optional<BlockPos> homePos = companion.getHomePos();
            if (homePos.isEmpty()) {
                continue;
            }
            RadiusCircleRenderer.drawCircle(
                    event.getPoseStack(), lineConsumer, homePos.get(), companion.getWorkRadius(), camPos, RED, GREEN, BLUE, ALPHA
            );
        }

        VertexConsumer wallConsumer = bufferSource.getBuffer(RenderType.debugQuads());
        for (int companionEntityId : WorkRadiusDebugState.visibleIds()) {
            Entity entity = level.getEntity(companionEntityId);
            if (!(entity instanceof CompanionEntity companion)) {
                continue;
            }
            Optional<BlockPos> homePos = companion.getHomePos();
            if (homePos.isEmpty()) {
                continue;
            }
            RadiusCircleRenderer.drawWall(
                    event.getPoseStack(), wallConsumer, homePos.get(), companion.getWorkRadius(), camPos,
                    RadiusCircleRenderer.WALL_BOTTOM_OFFSET, RadiusCircleRenderer.WALL_HEIGHT,
                    RED, GREEN, BLUE, RadiusCircleRenderer.WALL_ALPHA
            );
        }

        bufferSource.endBatch();
    }
}
