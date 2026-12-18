package com.dorosz.dropzone.client.feedback;

import java.util.List;
import java.util.OptionalDouble;

import com.dorosz.dropzone.ai.mining.OreBlocks;
import com.dorosz.dropzone.client.gui.GuiTheme;
import com.dorosz.dropzone.homebase.PartyFeedbackKind;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class OrderMarkerRenderer {
    private static final int BEAM_HEIGHT_BLOCKS = 5;
    private static final float BEAM_RADIUS = 0.2F;
    private static final float BEAM_GLOW_RADIUS = 0.25F;
    private static final double PAD_THICKNESS = 0.02D;
    private static final double OUTLINE_GROWTH = 0.04D;
    private static final double OUTLINE_WIDTH = 3.0D;

    private static final int MOVE_COLOR = GuiTheme.ACCENT_COLOR();
    private static final int ATTACK_COLOR = GuiTheme.DANGER_COLOR();
    private static final int MINE_COLOR = 0xFFE8B44A;

    private static final RenderType OUTLINE = RenderType.create(
            "dropzone_order_outline",
            DefaultVertexFormat.POSITION_COLOR_NORMAL,
            VertexFormat.Mode.LINES,
            1536,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
                    .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(OUTLINE_WIDTH)))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false)
    );

    private OrderMarkerRenderer() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        List<OrderMarkerBook.Entry<ClientOrderMarkers.Shape>> markers = ClientOrderMarkers.activeIn(level);
        if (markers.isEmpty()) {
            return;
        }

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        long now = level.getGameTime();

        for (OrderMarkerBook.Entry<ClientOrderMarkers.Shape> marker : markers) {
            float age = (now - marker.startedAtTick()) + partialTick;
            if (!OrderMarkerTimeline.isVisible(marker.kind(), age)) {
                continue;
            }
            float intensity = OrderMarkerTimeline.intensity(age, OrderMarkerTimeline.lifetimeTicks(marker.kind()));
            float glow = intensity * OrderMarkerTimeline.pulse(age);
            ClientOrderMarkers.Shape shape = marker.payload();
            if (marker.kind() == PartyFeedbackKind.MOVE) {
                drawBeam(poseStack, buffers, camera, shape.blocks(), intensity, glow, partialTick, now);
            } else if (marker.kind() == PartyFeedbackKind.ATTACK) {
                if (!AttackTargetOutline.isAvailable(event.getLevelRenderer())) {
                    drawTargetBox(poseStack, buffers, camera, level.getEntity(shape.targetEntityId()), glow, partialTick);
                }
            } else if (marker.kind() == PartyFeedbackKind.MINE) {
                drawVeinOutline(poseStack, buffers, camera, level, shape.blocks(), glow);
            }
        }
        buffers.endBatch();
    }

    private static void drawBeam(
            PoseStack poseStack, MultiBufferSource.BufferSource buffers, Vec3 camera, List<BlockPos> cells,
            float intensity, float glow, float partialTick, long gameTime
    ) {
        if (cells.isEmpty()) {
            return;
        }
        BlockPos cell = cells.get(0);
        poseStack.pushPose();
        poseStack.translate(cell.getX() - camera.x, cell.getY() - camera.y, cell.getZ() - camera.z);
        poseStack.scale(1.0F, intensity, 1.0F);
        BeaconRenderer.renderBeaconBeam(
                poseStack, buffers, BeaconRenderer.BEAM_LOCATION, partialTick, 1.0F, gameTime, 0, BEAM_HEIGHT_BLOCKS,
                MOVE_COLOR, BEAM_RADIUS, BEAM_GLOW_RADIUS
        );
        poseStack.popPose();

        AABB pad = new AABB(cell.getX(), cell.getY(), cell.getZ(), cell.getX() + 1.0D, cell.getY() + PAD_THICKNESS, cell.getZ() + 1.0D);
        drawBox(poseStack, buffers, camera, pad, MOVE_COLOR, glow);
    }

    private static void drawTargetBox(
            PoseStack poseStack, MultiBufferSource.BufferSource buffers, Vec3 camera, Entity target, float glow, float partialTick
    ) {
        if (target == null || !target.isAlive()) {
            return;
        }
        Vec3 drift = target.getPosition(partialTick).subtract(target.position());
        drawBox(poseStack, buffers, camera, target.getBoundingBox().move(drift).inflate(OUTLINE_GROWTH), ATTACK_COLOR, glow);
    }

    private static void drawVeinOutline(
            PoseStack poseStack, MultiBufferSource.BufferSource buffers, Vec3 camera, ClientLevel level, List<BlockPos> vein, float glow
    ) {
        for (BlockPos block : vein) {
            if (OreBlocks.isOre(level.getBlockState(block))) {
                drawBox(poseStack, buffers, camera, new AABB(block).inflate(OUTLINE_GROWTH / 4.0D), MINE_COLOR, glow);
            }
        }
    }

    private static void drawBox(
            PoseStack poseStack, MultiBufferSource.BufferSource buffers, Vec3 camera, AABB box, int argb, float opacity
    ) {
        VertexConsumer lines = buffers.getBuffer(OUTLINE);
        LevelRenderer.renderLineBox(
                poseStack, lines, box.move(-camera.x, -camera.y, -camera.z),
                FastColor.ARGB32.red(argb) / 255.0F, FastColor.ARGB32.green(argb) / 255.0F, FastColor.ARGB32.blue(argb) / 255.0F,
                opacity
        );
    }
}
