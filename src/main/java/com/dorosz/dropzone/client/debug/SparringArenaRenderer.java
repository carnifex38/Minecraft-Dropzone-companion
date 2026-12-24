package com.dorosz.dropzone.client.debug;

import com.dorosz.dropzone.sparring.SparringArena;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class SparringArenaRenderer {
    private SparringArenaRenderer() {}

    private static final float RED = 1.0F;
    private static final float GREEN = 0.45F;
    private static final float BLUE = 0.25F;
    private static final float ALPHA = 0.8F;

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || SparringArenaDisplayState.shownBells().isEmpty()) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        for (BlockPos bellPos : SparringArenaDisplayState.shownBells()) {
            if (!level.isLoaded(bellPos)) {
                continue;
            }
            if (!(level.getBlockEntity(bellPos) instanceof SparringBellBlockEntity bell)) {
                SparringArenaDisplayState.remove(bellPos);
                continue;
            }
            SparringArena arena = bell.arena();
            BlockPos centre = bell.arenaCentre();
            boolean square = arena.shape() == SparringArena.Shape.SQUARE;
            RenderType lines = RenderType.debugLineStrip(RadiusCircleRenderer.LINE_WIDTH);
            VertexConsumer lineConsumer = bufferSource.getBuffer(lines);
            if (square) {
                RadiusCircleRenderer.drawSquare(poseStack, lineConsumer, centre, arena.edge(), camPos, RED, GREEN, BLUE, ALPHA);
            } else {
                RadiusCircleRenderer.drawCircle(poseStack, lineConsumer, centre, arena.edge(), camPos, RED, GREEN, BLUE, ALPHA);
            }
            bufferSource.endBatch(lines);
            VertexConsumer wallConsumer = bufferSource.getBuffer(RenderType.debugQuads());
            if (square) {
                RadiusCircleRenderer.drawSquareWall(poseStack, wallConsumer, centre, arena.edge(), camPos,
                        RadiusCircleRenderer.WALL_BOTTOM_OFFSET, RadiusCircleRenderer.WALL_HEIGHT, RED, GREEN, BLUE, RadiusCircleRenderer.WALL_ALPHA);
            } else {
                RadiusCircleRenderer.drawWall(poseStack, wallConsumer, centre, arena.edge(), camPos,
                        RadiusCircleRenderer.WALL_BOTTOM_OFFSET, RadiusCircleRenderer.WALL_HEIGHT, RED, GREEN, BLUE, RadiusCircleRenderer.WALL_ALPHA);
            }
            bufferSource.endBatch(RenderType.debugQuads());
        }
    }
}
