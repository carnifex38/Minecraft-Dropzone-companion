package com.dorosz.dropzone.client.wheel;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import org.joml.Matrix4f;

final class WheelShapes {
    private WheelShapes() {
    }

    static void fillSector(
            Matrix4f pose,
            double centerX,
            double centerY,
            double innerRadius,
            double outerRadius,
            double startDegrees,
            double endDegrees,
            double gapPixels,
            int argb
    ) {
        double[] vertices = SectorOutline.vertices(centerX, centerY, innerRadius, outerRadius, startDegrees, endDegrees, gapPixels);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int index = 0; index < vertices.length; index += 2) {
            buffer.addVertex(pose, (float) vertices[index], (float) vertices[index + 1], 0.0F).setColor(argb);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    static void strokeSector(
            Matrix4f pose,
            double centerX,
            double centerY,
            double innerRadius,
            double outerRadius,
            double startDegrees,
            double endDegrees,
            double gapPixels,
            double thickness,
            int argb
    ) {
        double[] triangles = SectorOutline.borderTriangles(centerX, centerY, innerRadius, outerRadius, startDegrees, endDegrees, gapPixels, thickness);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int index = 0; index < triangles.length; index += 2) {
            buffer.addVertex(pose, (float) triangles[index], (float) triangles[index + 1], 0.0F).setColor(argb);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
}
