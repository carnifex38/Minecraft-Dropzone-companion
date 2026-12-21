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
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class WorkSitePreviewRenderer {
    private WorkSitePreviewRenderer() {}

    private record ColorSet(float fillR, float fillG, float fillB, float fillA, float gridR, float gridG, float gridB, float gridA) {}

    private static final ColorSet CORE_COLORS = new ColorSet(0.2F, 0.8F, 1.0F, 0.6F, 0.15F, 0.35F, 1.0F, 0.75F);
    private static final ColorSet BRANCH_COLORS = new ColorSet(0.3F, 1.0F, 0.3F, 0.6F, 0.2F, 0.85F, 0.2F, 0.75F);
    private static final ColorSet STAIRCASE_COLORS = new ColorSet(1.0F, 0.65F, 0.15F, 0.6F, 1.0F, 0.5F, 0.05F, 0.75F);
    private static final ColorSet SITE_STORAGE_COLORS = new ColorSet(0.8F, 0.4F, 1.0F, 0.25F, 0.7F, 0.3F, 0.95F, 0.6F);

    private static final double GRID_LINE_HALF_THICKNESS = 0.02D;
    private static final double GRID_FACE_OFFSET = 0.05D;

    private static final RenderType GRID_RENDER_TYPE = RenderType.create(
            "dropzone_worksite_preview_grid",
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
        DebugRenderer.renderFilledBox(
                poseStack, bufferSource, bounds.min(), bounds.max(), colors.fillR(), colors.fillG(), colors.fillB(), colors.fillA()
        );
        renderGrid(poseStack, bufferSource, camera, bounds, colors);
    }

    private static void renderGrid(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Camera camera, TunnelGeometry.Bounds bounds, ColorSet colors) {
        double minX = bounds.min().getX();
        double maxX = bounds.max().getX() + 1;
        double minY = bounds.min().getY();
        double maxY = bounds.max().getY() + 1;
        double minZ = bounds.min().getZ();
        double maxZ = bounds.max().getZ() + 1;

        VertexConsumer consumer = bufferSource.getBuffer(GRID_RENDER_TYPE);
        Vec3 cameraOffset = camera.getPosition().reverse();

        renderFace(poseStack, consumer, cameraOffset, Direction.Axis.X, minX - GRID_FACE_OFFSET, minY, maxY, minZ, maxZ, colors);
        renderFace(poseStack, consumer, cameraOffset, Direction.Axis.X, maxX + GRID_FACE_OFFSET, minY, maxY, minZ, maxZ, colors);
        renderFace(poseStack, consumer, cameraOffset, Direction.Axis.Y, minY - GRID_FACE_OFFSET, minX, maxX, minZ, maxZ, colors);
        renderFace(poseStack, consumer, cameraOffset, Direction.Axis.Y, maxY + GRID_FACE_OFFSET, minX, maxX, minZ, maxZ, colors);
        renderFace(poseStack, consumer, cameraOffset, Direction.Axis.Z, minZ - GRID_FACE_OFFSET, minX, maxX, minY, maxY, colors);
        renderFace(poseStack, consumer, cameraOffset, Direction.Axis.Z, maxZ + GRID_FACE_OFFSET, minX, maxX, minY, maxY, colors);
    }

    private static void renderFace(
            PoseStack poseStack, VertexConsumer consumer, Vec3 cameraOffset, Direction.Axis fixedAxis,
            double fixedValue, double aMin, double aMax, double bMin, double bMax, ColorSet colors
    ) {
        for (double aBoundary = aMin + 1; aBoundary < aMax; aBoundary += 1) {
            renderGridQuad(poseStack, consumer, cameraOffset, fixedAxis, fixedValue, aBoundary - GRID_LINE_HALF_THICKNESS, aBoundary + GRID_LINE_HALF_THICKNESS, bMin, bMax, colors);
        }
        for (double bBoundary = bMin + 1; bBoundary < bMax; bBoundary += 1) {
            renderGridQuad(poseStack, consumer, cameraOffset, fixedAxis, fixedValue, aMin, aMax, bBoundary - GRID_LINE_HALF_THICKNESS, bBoundary + GRID_LINE_HALF_THICKNESS, colors);
        }
    }

    private static void renderGridQuad(
            PoseStack poseStack, VertexConsumer consumer, Vec3 cameraOffset, Direction.Axis fixedAxis,
            double fixedValue, double aMin, double aMax, double bMin, double bMax, ColorSet colors
    ) {
        PoseStack.Pose pose = poseStack.last();
        switch (fixedAxis) {
            case X -> {
                float x = (float) (fixedValue + cameraOffset.x);
                float y0 = (float) (aMin + cameraOffset.y);
                float y1 = (float) (aMax + cameraOffset.y);
                float z0 = (float) (bMin + cameraOffset.z);
                float z1 = (float) (bMax + cameraOffset.z);
                consumer.addVertex(pose, x, y0, z0).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
                consumer.addVertex(pose, x, y0, z1).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
                consumer.addVertex(pose, x, y1, z1).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
                consumer.addVertex(pose, x, y1, z0).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
            }
            case Y -> {
                float y = (float) (fixedValue + cameraOffset.y);
                float x0 = (float) (aMin + cameraOffset.x);
                float x1 = (float) (aMax + cameraOffset.x);
                float z0 = (float) (bMin + cameraOffset.z);
                float z1 = (float) (bMax + cameraOffset.z);
                consumer.addVertex(pose, x0, y, z0).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
                consumer.addVertex(pose, x0, y, z1).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
                consumer.addVertex(pose, x1, y, z1).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
                consumer.addVertex(pose, x1, y, z0).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
            }
            case Z -> {
                float z = (float) (fixedValue + cameraOffset.z);
                float x0 = (float) (aMin + cameraOffset.x);
                float x1 = (float) (aMax + cameraOffset.x);
                float y0 = (float) (bMin + cameraOffset.y);
                float y1 = (float) (bMax + cameraOffset.y);
                consumer.addVertex(pose, x0, y0, z).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
                consumer.addVertex(pose, x1, y0, z).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
                consumer.addVertex(pose, x1, y1, z).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
                consumer.addVertex(pose, x0, y1, z).setColor(colors.gridR(), colors.gridG(), colors.gridB(), colors.gridA());
            }
        }
    }
}
