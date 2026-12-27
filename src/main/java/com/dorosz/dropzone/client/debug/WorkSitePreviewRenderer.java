package com.dorosz.dropzone.client.debug;

import com.dorosz.dropzone.ai.furnace.FurnaceWorkProfile;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.worksite.BranchGeometry;
import com.dorosz.dropzone.worksite.FieldGeometry;
import com.dorosz.dropzone.worksite.GroveGeometry;
import com.dorosz.dropzone.worksite.FurnaceSiteGeometry;
import com.dorosz.dropzone.worksite.SiteStorageGeometry;
import com.dorosz.dropzone.worksite.StorehouseGeometry;
import com.dorosz.dropzone.worksite.HusbandryGeometry;
import com.dorosz.dropzone.worksite.WorkshopGeometry;
import com.dorosz.dropzone.worksite.QuarryGeometry;
import com.dorosz.dropzone.worksite.TunnelGeometry;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class WorkSitePreviewRenderer {
    private WorkSitePreviewRenderer() {}

    private record ColorSet(float fillR, float fillG, float fillB, float fillA, float outlineR, float outlineG, float outlineB, float outlineA) {}

    private static final ColorSet CORE_COLORS = new ColorSet(0.2F, 0.8F, 1.0F, 0.6F, 0.15F, 0.35F, 1.0F, 0.75F);
    private static final ColorSet BRANCH_COLORS = new ColorSet(0.3F, 1.0F, 0.3F, 0.6F, 0.2F, 0.85F, 0.2F, 0.75F);
    private static final ColorSet STAIRCASE_COLORS = new ColorSet(1.0F, 0.65F, 0.15F, 0.6F, 1.0F, 0.5F, 0.05F, 0.75F);
    private static final ColorSet SITE_STORAGE_COLORS = new ColorSet(0.8F, 0.4F, 1.0F, 0.0F, 0.7F, 0.3F, 0.95F, 0.6F);

    private static final double OUTLINE_HALF_THICKNESS = 0.03D;

    private static final RenderType OUTLINE_RENDER_TYPE = RenderType.create(
            "dropzone_worksite_preview_outline",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false)
    );

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (!camera.isInitialized()) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();

        for (BlockPos pos : WorkSitePreviewState.visiblePositions()) {
            if (!(level.getBlockEntity(pos) instanceof WorkSiteMarkerBlockEntity site)) {
                continue;
            }
            if (site.isStorehouse()) {
                renderPiece(poseStack, bufferSource, camera, StorehouseGeometry.bounds(site), CORE_COLORS);
                continue;
            }
            if (WorkSitePreviewState.showsChestReach(pos)) {
                for (TunnelGeometry.Bounds reach : SiteStorageGeometry.reach(site)) {
                    renderPiece(poseStack, bufferSource, camera, reach, SITE_STORAGE_COLORS);
                }
            }
            if (site.category() == WorkJob.WOOD_CUTTING) {
                renderPiece(poseStack, bufferSource, camera, GroveGeometry.previewBounds(site), CORE_COLORS);
                continue;
            }
            if (site.category() == WorkJob.FARMING) {
                renderPiece(poseStack, bufferSource, camera, FieldGeometry.previewBounds(site), CORE_COLORS);
                continue;
            }
            if (site.category() == WorkJob.HUSBANDRY) {
                renderPiece(poseStack, bufferSource, camera, HusbandryGeometry.previewBounds(site), CORE_COLORS);
                continue;
            }
            if (site.category() == WorkJob.CRAFTING) {
                renderPiece(poseStack, bufferSource, camera, WorkshopGeometry.previewBounds(site), CORE_COLORS);
                continue;
            }
            if (FurnaceWorkProfile.isFurnaceJob(site.category())) {
                renderPiece(poseStack, bufferSource, camera, FurnaceSiteGeometry.previewBounds(site), CORE_COLORS);
                continue;
            }
            if (site.category() != WorkJob.MINING) {
                continue;
            }
            switch (site.miningTask()) {
                case TUNNEL -> renderPiece(poseStack, bufferSource, camera, TunnelGeometry.compute(site), CORE_COLORS);
                case BRANCH -> {
                    for (BranchGeometry.Piece piece : BranchGeometry.compute(site)) {
                        ColorSet colors = switch (piece.type()) {
                            case SHAFT -> CORE_COLORS;
                            case BRANCH -> BRANCH_COLORS;
                            case STAIRCASE -> STAIRCASE_COLORS;
                        };
                        renderPiece(poseStack, bufferSource, camera, piece.bounds(), colors);
                    }
                }
                case QUARRY -> {
                    for (QuarryGeometry.Piece piece : QuarryGeometry.compute(site)) {
                        ColorSet colors = switch (piece.type()) {
                            case CORE -> CORE_COLORS;
                            case STAIRCASE -> STAIRCASE_COLORS;
                        };
                        renderPiece(poseStack, bufferSource, camera, piece.bounds(), colors);
                    }
                }
                default -> {}
            }
        }
        bufferSource.endBatch();
    }

    private static void renderPiece(
            PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Camera camera, TunnelGeometry.Bounds bounds, ColorSet colors
    ) {
        if (colors.fillA() > 0.0F) {
            DebugRenderer.renderFilledBox(
                    poseStack, bufferSource, bounds.min(), bounds.max(), colors.fillR(), colors.fillG(), colors.fillB(), colors.fillA()
            );
        }
        renderOutline(poseStack, bufferSource, camera, bounds, colors);
    }

    private static void renderOutline(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Camera camera, TunnelGeometry.Bounds bounds, ColorSet colors) {
        Vec3 cameraPosition = camera.getPosition();
        float minX = (float) (bounds.min().getX() - cameraPosition.x);
        float maxX = (float) (bounds.max().getX() + 1 - cameraPosition.x);
        float minY = (float) (bounds.min().getY() - cameraPosition.y);
        float maxY = (float) (bounds.max().getY() + 1 - cameraPosition.y);
        float minZ = (float) (bounds.min().getZ() - cameraPosition.z);
        float maxZ = (float) (bounds.max().getZ() + 1 - cameraPosition.z);
        float t = (float) OUTLINE_HALF_THICKNESS;

        VertexConsumer consumer = bufferSource.getBuffer(OUTLINE_RENDER_TYPE);
        PoseStack.Pose pose = poseStack.last();

        for (float y : new float[] {minY, maxY}) {
            for (float z : new float[] {minZ, maxZ}) {
                addBeam(consumer, pose, minX - t, y - t, z - t, maxX + t, y + t, z + t, colors);
            }
        }
        for (float x : new float[] {minX, maxX}) {
            for (float z : new float[] {minZ, maxZ}) {
                addBeam(consumer, pose, x - t, minY + t, z - t, x + t, maxY - t, z + t, colors);
            }
        }
        for (float x : new float[] {minX, maxX}) {
            for (float y : new float[] {minY, maxY}) {
                addBeam(consumer, pose, x - t, y - t, minZ + t, x + t, y + t, maxZ - t, colors);
            }
        }
    }

    private static void addBeam(
            VertexConsumer consumer, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, ColorSet colors
    ) {
        addQuad(consumer, pose, colors, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        addQuad(consumer, pose, colors, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
        addQuad(consumer, pose, colors, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0);
        addQuad(consumer, pose, colors, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        addQuad(consumer, pose, colors, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
        addQuad(consumer, pose, colors, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
    }

    private static void addQuad(
            VertexConsumer consumer, PoseStack.Pose pose, ColorSet colors,
            float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz
    ) {
        consumer.addVertex(pose, ax, ay, az).setColor(colors.outlineR(), colors.outlineG(), colors.outlineB(), colors.outlineA());
        consumer.addVertex(pose, bx, by, bz).setColor(colors.outlineR(), colors.outlineG(), colors.outlineB(), colors.outlineA());
        consumer.addVertex(pose, cx, cy, cz).setColor(colors.outlineR(), colors.outlineG(), colors.outlineB(), colors.outlineA());
        consumer.addVertex(pose, dx, dy, dz).setColor(colors.outlineR(), colors.outlineG(), colors.outlineB(), colors.outlineA());
    }
}
