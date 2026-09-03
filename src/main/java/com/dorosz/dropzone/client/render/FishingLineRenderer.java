package com.dorosz.dropzone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class FishingLineRenderer {
    private FishingLineRenderer() {}

    private static final ResourceLocation TEXTURE_LOCATION = ResourceLocation.withDefaultNamespace("textures/entity/fishing_hook.png");
    private static final RenderType HOOK_RENDER_TYPE = RenderType.entityCutout(TEXTURE_LOCATION);
    private static final int LINE_SEGMENTS = 16;

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
        Vec3 camPos = event.getCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        ClientFishingHookCache.forEachActive((entityId, hookPos) -> {
            Entity owner = minecraft.level.getEntity(entityId);
            if (!(owner instanceof LivingEntity angler) || !owner.isAlive()) {
                return;
            }
            renderHookAndLine(poseStack, bufferSource, camPos, partialTick, angler, hookPos);
        });
        bufferSource.endBatch();
    }

    private static void renderHookAndLine(
            PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Vec3 camPos, float partialTick, LivingEntity angler, Vec3 hookPos
    ) {
        int packedLight = LevelRenderer.getLightColor(angler.level(), BlockPos.containing(hookPos));

        poseStack.pushPose();
        poseStack.translate(hookPos.x - camPos.x, hookPos.y - camPos.y, hookPos.z - camPos.z);

        poseStack.pushPose();
        poseStack.scale(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        PoseStack.Pose quadPose = poseStack.last();
        VertexConsumer quadConsumer = bufferSource.getBuffer(HOOK_RENDER_TYPE);
        vertex(quadConsumer, quadPose, packedLight, 0.0F, 0, 0, 1);
        vertex(quadConsumer, quadPose, packedLight, 1.0F, 0, 1, 1);
        vertex(quadConsumer, quadPose, packedLight, 1.0F, 1, 1, 0);
        vertex(quadConsumer, quadPose, packedLight, 0.0F, 1, 0, 0);
        poseStack.popPose();

        Vec3 handPos = getHandPos(angler, partialTick);
        Vec3 hookLineAnchor = hookPos.add(0.0, 0.25, 0.0);
        float dx = (float) (handPos.x - hookLineAnchor.x);
        float dy = (float) (handPos.y - hookLineAnchor.y);
        float dz = (float) (handPos.z - hookLineAnchor.z);
        VertexConsumer lineConsumer = bufferSource.getBuffer(RenderType.lineStrip());
        PoseStack.Pose linePose = poseStack.last();
        for (int j = 0; j <= LINE_SEGMENTS; j++) {
            stringVertex(dx, dy, dz, lineConsumer, linePose, fraction(j, LINE_SEGMENTS), fraction(j + 1, LINE_SEGMENTS));
        }

        poseStack.popPose();
    }

    private static Vec3 getHandPos(LivingEntity angler, float partialTick) {
        float f = angler.getPreciseBodyRotation(partialTick) * (float) (Math.PI / 180.0);
        double d0 = Mth.sin(f);
        double d1 = Mth.cos(f);
        float scale = angler.getScale();
        double d2 = 0.35 * scale;
        double d3 = 0.8 * scale;
        float crouchOffset = angler.isCrouching() ? -0.1875F : 0.0F;
        return angler.getEyePosition(partialTick).add(-d1 * d2 - d0 * d3, (double) crouchOffset - 0.65 * scale, -d0 * d2 + d1 * d3);
    }

    private static float fraction(int numerator, int denominator) {
        return (float) numerator / (float) denominator;
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, int packedLight, float x, int y, int u, int v) {
        consumer.addVertex(pose, x - 0.5F, (float) y - 0.5F, 0.0F)
                .setColor(-1)
                .setUv((float) u, (float) v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    private static void stringVertex(
            float x, float y, float z, VertexConsumer consumer, PoseStack.Pose pose, float stringFraction, float nextStringFraction
    ) {
        float f = x * stringFraction;
        float f1 = y * (stringFraction * stringFraction + stringFraction) * 0.5F + 0.25F;
        float f2 = z * stringFraction;
        float f3 = x * nextStringFraction - f;
        float f4 = y * (nextStringFraction * nextStringFraction + nextStringFraction) * 0.5F + 0.25F - f1;
        float f5 = z * nextStringFraction - f2;
        float f6 = Mth.sqrt(f3 * f3 + f4 * f4 + f5 * f5);
        f3 /= f6;
        f4 /= f6;
        f5 /= f6;
        consumer.addVertex(pose, f, f1, f2).setColor(-16777216).setNormal(pose, f3, f4, f5);
    }
}
