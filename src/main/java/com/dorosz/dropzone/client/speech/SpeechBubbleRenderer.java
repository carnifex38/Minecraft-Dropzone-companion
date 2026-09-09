package com.dorosz.dropzone.client.speech;

import java.util.List;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import org.joml.Matrix4f;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class SpeechBubbleRenderer {
    private static final int MAX_LINE_WIDTH = 150;
    private static final int PAD_X = 8;
    private static final int PAD_Y = 6;
    private static final int BORDER_INSET = 2;
    private static final int SHADOW_INSET = 5;
    private static final int CORNER_ACCENT_SIZE = 3;
    private static final int TAIL_HALF_WIDTH = 4;
    private static final int TAIL_HEIGHT = 6;
    private static final float RENDER_SCALE = 0.025F;
    private static final float HEIGHT_OFFSET = 0.5F;
    private static final int FULL_BRIGHT = 15728880;

    private static final RenderType SPEECH_BUBBLE_QUADS = RenderType.create(
            "dropzone_speech_bubble_quads",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false)
    );

    private SpeechBubbleRenderer() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Camera camera = minecraft.gameRenderer.getMainCamera();
        if (level == null || !camera.isInitialized()) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
        Font font = minecraft.font;

        ClientSpeechBubbleCache.forEachActive((entityId, line, alpha) -> {
            Entity entity = level.getEntity(entityId);
            if (entity == null || alpha <= 0.0F) {
                return;
            }
            renderBubble(poseStack, bufferSource, font, camera, entity, line, alpha);
        });
        bufferSource.endBatch();
    }

    private static void renderBubble(
            PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Font font,
            Camera camera, Entity entity, String line, float alpha
    ) {
        List<FormattedCharSequence> lines = font.split(FormattedText.of(line), MAX_LINE_WIDTH);
        int lineWidth = 0;
        for (FormattedCharSequence wrapped : lines) {
            lineWidth = Math.max(lineWidth, font.width(wrapped));
        }
        int textHeight = lines.size() * font.lineHeight;
        int boxWidth = lineWidth + PAD_X * 2;
        int boxHeight = textHeight + PAD_Y * 2;

        double worldX = entity.getX();
        double worldY = entity.getY() + entity.getBbHeight() + HEIGHT_OFFSET;
        double worldZ = entity.getZ();
        Vec3 camPos = camera.getPosition();

        poseStack.pushPose();
        poseStack.translate(worldX - camPos.x, worldY - camPos.y, worldZ - camPos.z);
        poseStack.mulPose(camera.rotation());
        poseStack.scale(RENDER_SCALE, -RENDER_SCALE, RENDER_SCALE);

        Matrix4f pose = poseStack.last().pose();
        BubbleStyle style = BubbleStyle.DEFAULT;
        VertexConsumer quads = bufferSource.getBuffer(SPEECH_BUBBLE_QUADS);

        float top = -boxHeight;
        float bottom = 0.0F;
        float left = -boxWidth / 2.0F;
        float right = boxWidth / 2.0F;

        quad(quads, pose, left - SHADOW_INSET, top - SHADOW_INSET, right + SHADOW_INSET, bottom + SHADOW_INSET, style.borderShadowColor(), alpha);
        quad(quads, pose, left - BORDER_INSET, top - BORDER_INSET, right + BORDER_INSET, bottom + BORDER_INSET, style.borderColor(), alpha);
        quad(quads, pose, left, top, right, bottom, style.panelColor(), alpha);

        corner(quads, pose, left - BORDER_INSET, top - BORDER_INSET, style.cornerAccentColor(), alpha);
        corner(quads, pose, right + BORDER_INSET, top - BORDER_INSET, style.cornerAccentColor(), alpha);
        corner(quads, pose, left - BORDER_INSET, bottom + BORDER_INSET, style.cornerAccentColor(), alpha);
        corner(quads, pose, right + BORDER_INSET, bottom + BORDER_INSET, style.cornerAccentColor(), alpha);

        triangle(
                quads, pose,
                -TAIL_HALF_WIDTH - SHADOW_INSET, bottom + SHADOW_INSET,
                TAIL_HALF_WIDTH + SHADOW_INSET, bottom + SHADOW_INSET,
                0.0F, bottom + TAIL_HEIGHT + SHADOW_INSET,
                style.tailShadowColor(), alpha
        );
        triangle(
                quads, pose,
                -TAIL_HALF_WIDTH, bottom,
                TAIL_HALF_WIDTH, bottom,
                0.0F, bottom + TAIL_HEIGHT,
                style.tailColor(), alpha
        );

        float textY = top + PAD_Y;
        for (FormattedCharSequence wrapped : lines) {
            float textX = -(float) font.width(wrapped) / 2.0F;
            font.drawInBatch(wrapped, textX, textY, withAlpha(style.textColor(), alpha), false, pose, bufferSource, Font.DisplayMode.NORMAL, 0, FULL_BRIGHT);
            textY += font.lineHeight;
        }

        poseStack.popPose();
    }

    private static void quad(VertexConsumer buffer, Matrix4f pose, float x0, float y0, float x1, float y1, int color, float alpha) {
        float r = red(color);
        float g = green(color);
        float b = blue(color);
        float a = alphaOf(color) * alpha;
        buffer.addVertex(pose, x0, y0, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(pose, x0, y1, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(pose, x1, y1, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(pose, x1, y0, 0.0F).setColor(r, g, b, a);
    }

    private static void corner(VertexConsumer buffer, Matrix4f pose, float centerX, float centerY, int color, float alpha) {
        float half = CORNER_ACCENT_SIZE / 2.0F;
        quad(buffer, pose, centerX - half, centerY - half, centerX + half, centerY + half, color, alpha);
    }

    private static void triangle(
            VertexConsumer buffer, Matrix4f pose, float x0, float y0, float x1, float y1, float x2, float y2, int color, float alpha
    ) {
        float r = red(color);
        float g = green(color);
        float b = blue(color);
        float a = alphaOf(color) * alpha;
        buffer.addVertex(pose, x0, y0, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(pose, x1, y1, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(pose, x2, y2, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(pose, x2, y2, 0.0F).setColor(r, g, b, a);
    }

    private static float red(int argb) {
        return ((argb >> 16) & 0xFF) / 255.0F;
    }

    private static float green(int argb) {
        return ((argb >> 8) & 0xFF) / 255.0F;
    }

    private static float blue(int argb) {
        return (argb & 0xFF) / 255.0F;
    }

    private static float alphaOf(int argb) {
        return ((argb >>> 24) & 0xFF) / 255.0F;
    }

    private static int withAlpha(int argb, float alphaMultiplier) {
        int baseAlpha = (argb >>> 24) & 0xFF;
        int newAlpha = Math.round(baseAlpha * alphaMultiplier);
        return (newAlpha << 24) | (argb & 0x00FFFFFF);
    }
}
