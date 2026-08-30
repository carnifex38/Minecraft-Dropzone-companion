package com.dorosz.dropzone.client.debug;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class RadiusCircleRenderer {
    private RadiusCircleRenderer() {}

    public static final double LINE_WIDTH = 3.0;
    public static final float WALL_BOTTOM_OFFSET = -2.0F;
    public static final float WALL_HEIGHT = 12.0F;
    public static final float WALL_ALPHA = 0.2F;

    private static final int SEGMENTS = 48;

    public static void drawCircle(
            PoseStack poseStack, VertexConsumer consumer, BlockPos center, int radius, Vec3 camPos,
            float red, float green, float blue, float alpha
    ) {
        PoseStack.Pose pose = poseStack.last();
        double centerX = center.getX() + 0.5D - camPos.x;
        double centerY = center.getY() + 0.5D - camPos.y;
        double centerZ = center.getZ() + 0.5D - camPos.z;

        for (int i = 0; i <= SEGMENTS; i++) {
            float angle = (float) (2.0 * Math.PI * i / SEGMENTS);
            double x = centerX + radius * Mth.cos(angle);
            double z = centerZ + radius * Mth.sin(angle);
            consumer.addVertex(pose, (float) x, (float) centerY, (float) z).setColor(red, green, blue, alpha);
        }
    }

    public static void drawWall(
            PoseStack poseStack, VertexConsumer consumer, BlockPos center, int radius, Vec3 camPos,
            float bottomOffset, float height, float red, float green, float blue, float alpha
    ) {
        PoseStack.Pose pose = poseStack.last();
        double centerX = center.getX() + 0.5D - camPos.x;
        double centerY = center.getY() + 0.5D - camPos.y;
        double centerZ = center.getZ() + 0.5D - camPos.z;
        float bottom = (float) centerY + bottomOffset;
        float top = bottom + height;

        double prevX = centerX + radius;
        double prevZ = centerZ;
        for (int i = 1; i <= SEGMENTS; i++) {
            float angle = (float) (2.0 * Math.PI * i / SEGMENTS);
            double x = centerX + radius * Mth.cos(angle);
            double z = centerZ + radius * Mth.sin(angle);

            consumer.addVertex(pose, (float) prevX, top, (float) prevZ).setColor(red, green, blue, alpha);
            consumer.addVertex(pose, (float) prevX, bottom, (float) prevZ).setColor(red, green, blue, alpha);
            consumer.addVertex(pose, (float) x, bottom, (float) z).setColor(red, green, blue, alpha);
            consumer.addVertex(pose, (float) x, top, (float) z).setColor(red, green, blue, alpha);

            prevX = x;
            prevZ = z;
        }
    }
}
