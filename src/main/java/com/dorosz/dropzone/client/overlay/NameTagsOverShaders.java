package com.dorosz.dropzone.client.overlay;

import com.dorosz.dropzone.client.healthbar.HealthBarTracker;
import java.lang.reflect.Method;

import com.dorosz.dropzone.entity.CompanionEntity;

import com.mojang.blaze3d.vertex.PoseStack;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

import org.joml.Matrix4f;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;

public final class NameTagsOverShaders {
    private static final float RENDER_SCALE = 0.025F;
    private static final double LIFT_ABOVE_THE_ATTACHMENT = 0.5D;
    private static final float BACKGROUND_OPACITY = 0.25F;
    private static final int FULL_STRENGTH_TEXT = 0xFFFFFFFF;
    private static final int FAINT_TEXT = 0x20FFFFFF;

    private static final Int2ObjectOpenHashMap<WaitingNameTag> WAITING = new Int2ObjectOpenHashMap<>();

    private NameTagsOverShaders() {}

    private static final Method SHOULD_SHOW_NAME =
            ObfuscationReflectionHelper.findMethod(EntityRenderer.class, "shouldShowName", Entity.class);

    private record WaitingNameTag(Entity entity, Component name, int packedLight) {}

    public static void drawLater(Entity entity, Component name, int packedLight) {
        WAITING.put(entity.getId(), new WaitingNameTag(entity, name, packedLight));
    }

    public static void onRenderNameTag(RenderNameTagEvent event) {
        Entity entity = event.getEntity();
        if (entity instanceof CompanionEntity || !DrawnOverShaders.isOn() || !wouldBeDrawn(event)) {
            return;
        }
        event.setCanRender(TriState.FALSE);
        double distanceSquared = Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(entity);
        if (ClientHooks.isNameplateInRenderDistance(entity, distanceSquared)) {
            drawLater(entity, event.getContent(), event.getPackedLight());
        }
    }

    private static boolean wouldBeDrawn(RenderNameTagEvent event) {
        if (!event.canRender().isDefault()) {
            return event.canRender().isTrue();
        }
        try {
            return (boolean) SHOULD_SHOW_NAME.invoke(event.getEntityRenderer(), event.getEntity());
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return false;
        }
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (!DrawnOverShaders.isTheStageAfterTheShaderPack(event) || WAITING.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Camera camera = minecraft.gameRenderer.getMainCamera();
        if (level == null || !camera.isInitialized() || !DrawnOverShaders.isOn()) {
            WAITING.clear();
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        int background = (int) (minecraft.options.getBackgroundOpacity(BACKGROUND_OPACITY) * 255.0F) << 24;
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
        PoseStack poseStack = DrawnOverShaders.begin(event);
        for (WaitingNameTag waiting : WAITING.values()) {
            draw(poseStack, bufferSource, minecraft.font, level, camera, waiting, background, partialTick);
        }
        bufferSource.endBatch();
        DrawnOverShaders.end(event);
        WAITING.clear();
    }

    private static void draw(
            PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Font font, ClientLevel level, Camera camera,
            WaitingNameTag waiting, int background, float partialTick
    ) {
        Entity entity = waiting.entity();
        Vec3 attachment = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getViewYRot(partialTick));
        if (attachment == null || entity.isRemoved()) {
            return;
        }
        Vec3 anchor = entity.getPosition(partialTick).add(
                attachment.x,
                attachment.y + LIFT_ABOVE_THE_ATTACHMENT + HealthBarTracker.nameTagLift(entity.getId()),
                attachment.z);
        boolean inPlainSight = DrawnOverShaders.isInPlainSight(level, camera, anchor);
        if (!inPlainSight && entity.isDiscrete()) {
            return;
        }
        Vec3 camPos = camera.getPosition();
        poseStack.pushPose();
        poseStack.translate(anchor.x - camPos.x, anchor.y - camPos.y, anchor.z - camPos.z);
        poseStack.mulPose(camera.rotation());
        poseStack.scale(RENDER_SCALE, -RENDER_SCALE, RENDER_SCALE);
        Matrix4f pose = poseStack.last().pose();
        float left = -font.width(waiting.name()) / 2.0F;
        font.drawInBatch(
                waiting.name(), left, 0.0F, inPlainSight ? FULL_STRENGTH_TEXT : FAINT_TEXT, false, pose, bufferSource,
                Font.DisplayMode.SEE_THROUGH, background, waiting.packedLight());
        poseStack.popPose();
    }
}
