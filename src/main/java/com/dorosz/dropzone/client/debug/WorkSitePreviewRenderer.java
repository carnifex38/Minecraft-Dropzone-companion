package com.dorosz.dropzone.client.debug;

import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.worksite.BranchGeometry;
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

    // Cyan - Tunnel's own preview color, reused for Branch's shaft since both represent the mined
    // access corridor.
    private static final ColorSet CORE_COLORS = new ColorSet(0.2F, 0.8F, 1.0F, 0.6F, 0.15F, 0.35F, 1.0F, 0.75F);
    // Green - Branch's mined side tunnels, distinct from the shaft so the two read apart at a glance.
    private static final ColorSet BRANCH_COLORS = new ColorSet(0.3F, 1.0F, 0.3F, 0.6F, 0.2F, 0.85F, 0.2F, 0.75F);
    // Amber - the staircase column is placed, not mined, so it gets its own color rather than reading
    // as another dig target.
    private static final ColorSet STAIRCASE_COLORS = new ColorSet(1.0F, 0.65F, 0.15F, 0.6F, 1.0F, 0.5F, 0.05F, 0.75F);

    private static final double GRID_LINE_HALF_THICKNESS = 0.02D;
    // Pushes each grid line just outside the fill's own surface, purely cosmetic breathing room -
    // GRID_RENDER_TYPE ignores depth entirely, so this isn't load-bearing for visibility the way it
    // would be for ordinary depth-tested geometry.
    private static final double GRID_FACE_OFFSET = 0.05D;

    /**
     * A dedicated render type rather than reusing {@code DebugRenderer.renderFilledBox} or vanilla's
     * {@code RenderType.debugQuads()}, both tried and rejected live before this one:
     * {@code renderFilledBox} is backed by a triangle strip with backface culling left at its
     * default (enabled), so the grid only ever rendered from one side; {@code debugQuads()} disables
     * culling but still depth-tests and depth-writes by default, and since the fill (a different
     * render type entirely) does too, {@code MultiBufferSource.BufferSource} flushes different
     * render types in a fixed internal order it decides for itself, not the order this renderer
     * calls them in - so which one ends up "in front" for depth purposes never actually tracked
     * which was geometrically closer to the camera, and the grid again only showed from one side.
     * {@code NO_DEPTH_TEST} (GL_ALWAYS) sidesteps the ordering question entirely - the same way this
     * mod's own pathfinding debug overlay already renders through terrain, for the same "must always
     * be visible" reason. {@code COLOR_WRITE} (not {@code COLOR_DEPTH_WRITE}) keeps it from writing
     * bogus depth values into the buffer for whatever renders next.
     */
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
            if (!(level.getBlockEntity(pos) instanceof WorkSiteMarkerBlockEntity site) || site.category() != WorkJob.MINING) {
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
        // Do not offset bounds.max() here - AABB.encapsulatingFullBlocks (called internally by this
        // BlockPos overload of renderFilledBox) already adds its own +1 to the max corner, to turn an
        // inclusive block coordinate into an exclusive one. A prior version of this line added a
        // second +1 on top of that (bounds.max().offset(1, 1, 1)), silently rendering the fill one
        // full block larger than the real dig volume in every dimension - every single Tunnel preview
        // ever shown, for as long as this feature has existed. This is exactly what renderGrid below
        // must not do, since it builds its own AABB directly rather than going through this helper -
        // it already gets this right with a single +1.
        DebugRenderer.renderFilledBox(
                poseStack, bufferSource, bounds.min(), bounds.max(), colors.fillR(), colors.fillG(), colors.fillB(), colors.fillA()
        );
        renderGrid(poseStack, bufferSource, camera, bounds, colors);
    }

    /**
     * Grids all six faces of the dig volume into individual unit cells, not just the two ends - a
     * companion mining a Tunnel wrong has been reported from every angle over the course of building
     * this (approaching from outside, standing inside mid-dig, looking back out), so the grid needs
     * to read correctly from any of them rather than only the two faces a viewer happens to be lined
     * up with. Expressed purely in world X/Y/Z rather than the marker's own forward/side/up frame:
     * every face gets gridded the same way regardless of which cardinal direction the marker faces,
     * so there's no "which axis is which" branching to get wrong here.
     */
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

    /**
     * Draws one flat grid-line quad on the plane where {@code fixedAxis} equals {@code fixedValue},
     * spanning {@code [aMin, aMax]} x {@code [bMin, bMax]} in the other two axes (in ascending axis
     * order - Y then Z if X is fixed, X then Z if Y is fixed, X then Y if Z is fixed). Coordinates
     * are converted to camera-relative here (matching what {@code DebugRenderer}'s {@code BlockPos}
     * overloads do internally), since the poseStack active during this render stage expects
     * camera-relative, not world, coordinates.
     */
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
