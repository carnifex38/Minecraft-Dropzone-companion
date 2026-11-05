package com.dorosz.dropzone.client.debug;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.dorosz.dropzone.network.CompanionKitingDebugPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class KitingDebugRenderer {
    private KitingDebugRenderer() {}

    private static final double LINE_WIDTH = 3.0D;
    private static final double FLOOR_OFFSET = 0.1D;
    private static final double WEDGE_RADIUS = 4.0D;
    private static final double HEADING_LENGTH = 3.0D;
    private static final float STRIKE_RING_ALPHA = 0.3F;
    private static final float[] STRIKE_RING_COLOR = {0.85F, 0.85F, 0.85F};
    private static final double ARROW_BARB_LENGTH = 0.6D;
    private static final double ARROW_BARB_ANGLE = Math.toRadians(150.0D);
    private static final double SINGLE_CHASER_MARK_RADIUS = 0.5D;
    private static final int ARC_SEGMENTS = 12;
    private static final int RING_SEGMENTS = 32;
    private static final float SHAPE_ALPHA = 0.9F;
    private static final float RING_ALPHA = 0.45F;
    private static final float[] HULL_COLOR = {1.0F, 0.2F, 0.2F};
    private static final float[] GAP_COLOR = {0.1F, 0.8F, 0.6F};
    private static final float[][] PACE_COLORS = {
            {0.9F, 0.9F, 0.9F},
            {1.0F, 0.85F, 0.2F},
            {1.0F, 0.45F, 0.1F},
    };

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
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        RenderType lineStrip = RenderType.debugLineStrip(LINE_WIDTH);
        PoseStack poseStack = event.getPoseStack();

        ClientKitingDebugCache.forEachActive(picture -> {
            Entity entity = level.getEntity(picture.entityId());
            if (entity == null) {
                return;
            }
            Vec3 center = entity.getPosition(partialTick).add(0.0D, FLOOR_OFFSET, 0.0D);
            float[] paceColor = PACE_COLORS[Math.max(0, Math.min(PACE_COLORS.length - 1, picture.pace()))];

            drawChaserOutline(poseStack, bufferSource, lineStrip, picture.chasers(), center.y, camPos);
            drawGap(poseStack, bufferSource, lineStrip, center, picture.gapBisectorDegrees(), picture.gapWidthDegrees(), camPos);
            drawRing(poseStack, bufferSource, lineStrip, center, picture.backOffRange(), camPos, paceColor, RING_ALPHA);
            drawRing(poseStack, bufferSource, lineStrip, center, picture.strikeRange(), camPos, STRIKE_RING_COLOR, STRIKE_RING_ALPHA);
            if (picture.heading().lengthSqr() > 0.0D) {
                drawHeading(poseStack, bufferSource, lineStrip, center, picture.heading(), camPos, paceColor);
            }
        });
    }

    private static void drawChaserOutline(
            PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, RenderType type,
            List<Vec3> chasers, double y, Vec3 camPos
    ) {
        if (chasers.isEmpty()) {
            return;
        }
        List<Vec3> outline = chasers.size() == 1 ? singleChaserMark(chasers.get(0)) : convexHull(chasers);
        VertexConsumer consumer = bufferSource.getBuffer(type);
        PoseStack.Pose pose = poseStack.last();
        for (int i = 0; i <= outline.size(); i++) {
            Vec3 point = outline.get(i % outline.size());
            addVertex(consumer, pose, point.x, y, point.z, camPos, HULL_COLOR, SHAPE_ALPHA);
        }
        bufferSource.endBatch(type);
    }

    private static void drawGap(
            PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, RenderType type,
            Vec3 center, float bisectorDegrees, float widthDegrees, Vec3 camPos
    ) {
        VertexConsumer consumer = bufferSource.getBuffer(type);
        PoseStack.Pose pose = poseStack.last();
        if (widthDegrees <= 0.0F) {
            double radians = Math.toRadians(bisectorDegrees);
            addVertex(consumer, pose, center.x, center.y, center.z, camPos, GAP_COLOR, SHAPE_ALPHA);
            addVertex(consumer, pose, center.x + Math.cos(radians) * WEDGE_RADIUS, center.y,
                    center.z + Math.sin(radians) * WEDGE_RADIUS, camPos, GAP_COLOR, SHAPE_ALPHA);
            bufferSource.endBatch(type);
            return;
        }
        double start = Math.toRadians(bisectorDegrees - widthDegrees / 2.0F);
        double sweep = Math.toRadians(widthDegrees);
        addVertex(consumer, pose, center.x, center.y, center.z, camPos, GAP_COLOR, SHAPE_ALPHA);
        for (int i = 0; i <= ARC_SEGMENTS; i++) {
            double angle = start + sweep * i / ARC_SEGMENTS;
            addVertex(consumer, pose, center.x + Math.cos(angle) * WEDGE_RADIUS, center.y,
                    center.z + Math.sin(angle) * WEDGE_RADIUS, camPos, GAP_COLOR, SHAPE_ALPHA);
        }
        addVertex(consumer, pose, center.x, center.y, center.z, camPos, GAP_COLOR, SHAPE_ALPHA);
        bufferSource.endBatch(type);
    }

    private static void drawRing(
            PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, RenderType type,
            Vec3 center, double radius, Vec3 camPos, float[] color, float alpha
    ) {
        if (radius <= 0.0D) {
            return;
        }
        VertexConsumer consumer = bufferSource.getBuffer(type);
        PoseStack.Pose pose = poseStack.last();
        for (int i = 0; i <= RING_SEGMENTS; i++) {
            double angle = 2.0D * Math.PI * i / RING_SEGMENTS;
            addVertex(consumer, pose, center.x + Math.cos(angle) * radius, center.y,
                    center.z + Math.sin(angle) * radius, camPos, color, alpha);
        }
        bufferSource.endBatch(type);
    }

    private static void drawHeading(
            PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, RenderType type,
            Vec3 center, Vec3 heading, Vec3 camPos, float[] color
    ) {
        Vec3 direction = heading.normalize();
        Vec3 tip = center.add(direction.scale(HEADING_LENGTH));
        double headingAngle = Math.atan2(direction.z, direction.x);
        Vec3 leftBarb = tip.add(Math.cos(headingAngle + ARROW_BARB_ANGLE) * ARROW_BARB_LENGTH, 0.0D,
                Math.sin(headingAngle + ARROW_BARB_ANGLE) * ARROW_BARB_LENGTH);
        Vec3 rightBarb = tip.add(Math.cos(headingAngle - ARROW_BARB_ANGLE) * ARROW_BARB_LENGTH, 0.0D,
                Math.sin(headingAngle - ARROW_BARB_ANGLE) * ARROW_BARB_LENGTH);

        VertexConsumer consumer = bufferSource.getBuffer(type);
        PoseStack.Pose pose = poseStack.last();
        addVertex(consumer, pose, center.x, center.y, center.z, camPos, color, SHAPE_ALPHA);
        addVertex(consumer, pose, tip.x, tip.y, tip.z, camPos, color, SHAPE_ALPHA);
        addVertex(consumer, pose, leftBarb.x, leftBarb.y, leftBarb.z, camPos, color, SHAPE_ALPHA);
        addVertex(consumer, pose, tip.x, tip.y, tip.z, camPos, color, SHAPE_ALPHA);
        addVertex(consumer, pose, rightBarb.x, rightBarb.y, rightBarb.z, camPos, color, SHAPE_ALPHA);
        bufferSource.endBatch(type);
    }

    private static void addVertex(
            VertexConsumer consumer, PoseStack.Pose pose, double x, double y, double z, Vec3 camPos, float[] color, float alpha
    ) {
        consumer.addVertex(pose, (float) (x - camPos.x), (float) (y - camPos.y), (float) (z - camPos.z))
                .setColor(color[0], color[1], color[2], alpha);
    }

    private static List<Vec3> singleChaserMark(Vec3 chaser) {
        return List.of(
                chaser.add(SINGLE_CHASER_MARK_RADIUS, 0.0D, 0.0D),
                chaser.add(0.0D, 0.0D, SINGLE_CHASER_MARK_RADIUS),
                chaser.add(-SINGLE_CHASER_MARK_RADIUS, 0.0D, 0.0D),
                chaser.add(0.0D, 0.0D, -SINGLE_CHASER_MARK_RADIUS)
        );
    }

    private static List<Vec3> convexHull(List<Vec3> points) {
        List<Vec3> sorted = new ArrayList<>(points);
        sorted.sort(Comparator.comparingDouble((Vec3 point) -> point.x).thenComparingDouble(point -> point.z));
        if (sorted.size() < 3) {
            return sorted;
        }
        List<Vec3> hull = new ArrayList<>(sorted.size() * 2);
        for (Vec3 point : sorted) {
            while (hull.size() >= 2 && cross(hull.get(hull.size() - 2), hull.get(hull.size() - 1), point) <= 0.0D) {
                hull.remove(hull.size() - 1);
            }
            hull.add(point);
        }
        int lowerHullSize = hull.size() + 1;
        for (int i = sorted.size() - 2; i >= 0; i--) {
            Vec3 point = sorted.get(i);
            while (hull.size() >= lowerHullSize && cross(hull.get(hull.size() - 2), hull.get(hull.size() - 1), point) <= 0.0D) {
                hull.remove(hull.size() - 1);
            }
            hull.add(point);
        }
        hull.remove(hull.size() - 1);
        return hull;
    }

    private static double cross(Vec3 origin, Vec3 a, Vec3 b) {
        return (a.x - origin.x) * (b.z - origin.z) - (a.z - origin.z) * (b.x - origin.x);
    }
}
