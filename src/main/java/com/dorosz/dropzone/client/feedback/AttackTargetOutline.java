package com.dorosz.dropzone.client.feedback;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.client.gui.GuiTheme;
import com.dorosz.dropzone.homebase.PartyFeedbackKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class AttackTargetOutline {
    private static final int OUTLINE_COLOR = GuiTheme.DANGER_COLOR();
    private static final int OPAQUE = 255;

    private AttackTargetOutline() {}

    public static boolean isAvailable(LevelRenderer levelRenderer) {
        return levelRenderer.shouldShowEntityOutlines();
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LevelRenderer levelRenderer = event.getLevelRenderer();
        if (level == null || !isAvailable(levelRenderer)) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        List<Entity> targets = visibleTargets(level, partialTick);
        if (targets.isEmpty()) {
            return;
        }

        Vec3 camera = event.getCamera().getPosition();
        Frustum frustum = event.getFrustum();
        PoseStack poseStack = event.getPoseStack();
        EntityRenderDispatcher dispatcher = minecraft.getEntityRenderDispatcher();
        OutlineBufferSource outlines = minecraft.renderBuffers().outlineBufferSource();
        outlines.setColor(
                FastColor.ARGB32.red(OUTLINE_COLOR), FastColor.ARGB32.green(OUTLINE_COLOR), FastColor.ARGB32.blue(OUTLINE_COLOR), OPAQUE
        );
        MultiBufferSource silhouetteOnly = new SilhouetteOnlySource(outlines);

        boolean drewAny = false;
        for (Entity target : targets) {
            if (!dispatcher.shouldRender(target, frustum, camera.x, camera.y, camera.z)) {
                continue;
            }
            Vec3 position = target.getPosition(partialTick);
            float yaw = Mth.lerp(partialTick, target.yRotO, target.getYRot());
            dispatcher.render(
                    target, position.x - camera.x, position.y - camera.y, position.z - camera.z, yaw, partialTick, poseStack,
                    silhouetteOnly, dispatcher.getPackedLightCoords(target, partialTick)
            );
            drewAny = true;
        }
        if (drewAny) {
            levelRenderer.requestOutlineEffect();
        }
    }

    private static List<Entity> visibleTargets(ClientLevel level, float partialTick) {
        List<Entity> targets = new ArrayList<>();
        long now = level.getGameTime();
        for (OrderMarkerBook.Entry<ClientOrderMarkers.Shape> marker : ClientOrderMarkers.activeIn(level)) {
            if (marker.kind() != PartyFeedbackKind.ATTACK) {
                continue;
            }
            float age = (now - marker.startedAtTick()) + partialTick;
            if (!OrderMarkerTimeline.isVisible(marker.kind(), age)) {
                continue;
            }
            Entity target = level.getEntity(marker.payload().targetEntityId());
            if (target != null && target.isAlive() && !targets.contains(target)) {
                targets.add(target);
            }
        }
        return targets;
    }

    private record SilhouetteOnlySource(OutlineBufferSource outlines) implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType renderType) {
            if (renderType.isOutline()) {
                return outlines.getBuffer(renderType);
            }
            Optional<RenderType> silhouette = renderType.outline();
            return silhouette.isPresent() ? outlines.getBuffer(silhouette.get()) : DiscardedVertices.INSTANCE;
        }
    }

    private enum DiscardedVertices implements VertexConsumer {
        INSTANCE;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float normalX, float normalY, float normalZ) {
            return this;
        }
    }
}
