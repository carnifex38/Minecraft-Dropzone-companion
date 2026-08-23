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

/**
 * Draws a flat circle outline at HomePos, sized to HomeRadius, for every companion id
 * HomeRadiusDebugState currently has toggled on - Peter's own follow-up ask, "a debug setting...
 * that would enable the player to see the Home radius." Needs no network payload at all: unlike
 * PathDebugRenderer (which draws a Path the SERVER must actively push every time it changes,
 * since pathfinding happens server-side and changes every tick), HomePos/HomeRadius are already
 * real synced SynchedEntityData on CompanionEntity (M1) - this reads them directly off whatever
 * CompanionEntity instance is already loaded client-side, the same as any other already-synced
 * entity state this mod's UI reads (e.g. CompanionScreen's own status labels).
 *
 * Mirrors PathDebugRenderer's own registration shape (called from DropzoneClient's single
 * onRenderLevelStage hook, same Stage.AFTER_PARTICLES, same self-contained
 * bufferSource/endBatch() pattern) but draws its own geometry directly rather than delegating to
 * an existing vanilla renderer - no vanilla "draw a circle" debug primitive exists the way
 * PathfindingRenderer.renderPath() did for paths. Uses the exact real camera-relative rendering
 * convention already established for PathDebugRenderer (verified via decompiled source during
 * planning: RenderLevelStageEvent's own PoseStack is NOT pre-translated to world space, so every
 * vertex must be offset by -camPos manually) and the real vanilla LevelRenderer.renderLineBox()
 * technique for building line vertices (consumer.addVertex(pose, x, y, z).setColor(...)) - just
 * with RenderType.debugLineStrip(width) (a real vanilla debug-purpose LINE_STRIP render type
 * with adjustable width, confirmed via decompiled source) instead of paired GL_LINES segments,
 * since a circle is naturally one continuous connected loop.
 */
public final class HomeRadiusDebugRenderer {
    private HomeRadiusDebugRenderer() {}

    /** Vertices around the circumference - low enough to stay cheap every frame for however many
     *  companions are toggled on at once, high enough that the circle reads as smooth rather than
     *  visibly faceted at the radii this feature actually uses (8-64 blocks). */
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
        // <= SEGMENTS (not < SEGMENTS) so the last vertex lands back on the first point - LINE_STRIP
        // needs the loop explicitly closed, or it reads as a C-shape with one open gap.
        for (int i = 0; i <= SEGMENTS; i++) {
            float angle = (float) (2.0 * Math.PI * i / SEGMENTS);
            double x = centerX + radius * Mth.cos(angle);
            double z = centerZ + radius * Mth.sin(angle);
            consumer.addVertex(pose, (float) x, (float) centerY, (float) z).setColor(RED, GREEN, BLUE, ALPHA);
        }
    }
}
