package com.dorosz.dropzone.client.speech;

import java.util.List;

import com.dorosz.dropzone.client.healthbar.HealthBarTracker;
import com.dorosz.dropzone.client.overlay.DrawnOverShaders;
import com.dorosz.dropzone.entity.CompanionBody;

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
    private static final float HEIGHT_OFFSET = 1.0F;
    private static final int FULL_BRIGHT = 15728880;
    private static final float GHOST_ALPHA_FACTOR = 0.35F;
    private static final float NOT_OVER_SHADERS = -1.0F;

    // Color only, no depth write - for the genuinely translucent panel, so sky/clouds keep tinting
    // through its interior.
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

    // Same as above, plus vanilla's own POLYGON_OFFSET_LAYERING - the exact mechanism behind
    // Font.DisplayMode.POLYGON_OFFSET, built for a decal that must reliably render in front of a
    // coplanar surface. Biases the depth test at the GPU level by a hardware-precision-relative amount,
    // not a real position change, so it can't tip the corner accents behind nearby terrain the way a
    // manual world-space Z nudge did (live-confirmed: that approach caused visible gaps in the shadow
    // ring whenever the companion stood close to a wall). Used only for the corner accents, which
    // overlap the shadow ring by design at each corner.
    private static final RenderType SPEECH_BUBBLE_QUADS_FRONT = RenderType.create(
            "dropzone_speech_bubble_quads_front",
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
                    .setLayeringState(RenderStateShard.POLYGON_OFFSET_LAYERING)
                    .createCompositeState(false)
    );

    // Writes real depth (like vanilla's own normal text render type) so that clouds/particles drawn
    // later in the same frame correctly depth-test against these shapes instead of painting straight
    // over the frame wherever it sat in front of open sky. Used for the shadow ring and tail shadow,
    // which are meant to sit behind everything else anyway.
    private static final RenderType SPEECH_BUBBLE_QUADS_OPAQUE = RenderType.create(
            "dropzone_speech_bubble_quads_opaque",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_DEPTH_WRITE)
                    .createCompositeState(false)
    );

    // Same as SPEECH_BUBBLE_QUADS_OPAQUE plus POLYGON_OFFSET_LAYERING (see SPEECH_BUBBLE_QUADS_FRONT) -
    // used for the border ring and tail, which overlap their own shadow counterpart by design and need
    // to reliably win the depth test there without a real position change.
    private static final RenderType SPEECH_BUBBLE_QUADS_OPAQUE_FRONT = RenderType.create(
            "dropzone_speech_bubble_quads_opaque_front",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_DEPTH_WRITE)
                    .setLayeringState(RenderStateShard.POLYGON_OFFSET_LAYERING)
                    .createCompositeState(false)
    );

    // Same shapes, minus the depth test and the depth write, exactly like vanilla's own
    // TEXT_BACKGROUND_SEE_THROUGH: lets the ghost pass paint through solid blocks the way the
    // companion's own name tag does, without disturbing the depth buffer the normal pass just wrote.
    private static final RenderType SPEECH_BUBBLE_QUADS_SEE_THROUGH = RenderType.create(
            "dropzone_speech_bubble_quads_see_through",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false)
    );

    private SpeechBubbleRenderer() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        // AFTER_PARTICLES fires while Fabulous graphics has the offscreen "particles" target bound
        // (RenderStateShard.PARTICLES_TARGET.setupRenderState() in LevelRenderer.renderLevel) - anything
        // drawn there gets composited back afterward, which discards a NO_DEPTH_TEST draw's whole point.
        // AFTER_ENTITIES fires right after entities (and their name tags) flush to the real main target,
        // before that target swap ever happens this frame - the same place the name tag's own
        // see-through render pass actually works from.
        if (event.getStage() != DrawnOverShaders.stage()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Camera camera = minecraft.gameRenderer.getMainCamera();
        if (level == null || !camera.isInitialized()) {
            return;
        }
        PoseStack poseStack = DrawnOverShaders.begin(event);
        boolean overShaders = DrawnOverShaders.isTheStageAfterTheShaderPack(event);
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
        Font font = minecraft.font;
        // Entities (and everything vanilla renders alongside them, name tags included) are drawn at an
        // interpolated position blended between their last tick and their current one, which is what
        // makes movement look smooth at any framerate despite the entity itself only actually moving 20
        // times a second - Entity.getPosition(partialTick) is the same lerp LevelRenderer's own entity
        // loop uses. Reading entity.getX()/getY()/getZ() directly here would snap once per tick instead.
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        ClientSpeechBubbleCache.forEachActive((entityId, line, alpha) -> {
            Entity entity = level.getEntity(entityId);
            if (entity == null || alpha <= 0.0F) {
                return;
            }
            float sightFactor = overShaders ? DrawnOverShaders.alphaFactorAt(level, camera, bubbleAnchor(entity, partialTick)) : NOT_OVER_SHADERS;
            renderBubble(poseStack, bufferSource, font, camera, entity, line, alpha, partialTick, sightFactor);
        });
        bufferSource.endBatch();
        DrawnOverShaders.end(event);
    }

    private static void renderBubble(
            PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Font font,
            Camera camera, Entity entity, String line, float alpha, float partialTick, float sightFactor
    ) {
        List<FormattedCharSequence> lines = font.split(FormattedText.of(line), MAX_LINE_WIDTH);
        int lineWidth = 0;
        for (FormattedCharSequence wrapped : lines) {
            lineWidth = Math.max(lineWidth, font.width(wrapped));
        }
        int textHeight = lines.size() * font.lineHeight;
        int boxWidth = lineWidth + PAD_X * 2;
        int boxHeight = textHeight + PAD_Y * 2;

        Vec3 anchor = bubbleAnchor(entity, partialTick);
        double worldX = anchor.x;
        double worldY = anchor.y;
        double worldZ = anchor.z;
        Vec3 camPos = camera.getPosition();

        // Proven-correct positioning/orientation, live-tested across the original 5 rounds plus this
        // session's own AFTER_LEVEL detour: AFTER_LEVEL provides poseStack=null (a disconnected fresh
        // identity) and two independent attempts at rebuilding this transform from
        // event.getModelViewMatrix() directly both introduced real position/facing regressions.
        // AFTER_ENTITIES carries this same real pose stack, so the transform itself is unchanged.
        poseStack.pushPose();
        poseStack.translate(worldX - camPos.x, worldY - camPos.y, worldZ - camPos.z);
        poseStack.mulPose(camera.rotation());
        poseStack.scale(RENDER_SCALE, -RENDER_SCALE, RENDER_SCALE);

        Matrix4f pose = poseStack.last().pose();
        BubbleStyle style = BubbleStyle.DEFAULT;

        float top = -boxHeight;
        float bottom = 0.0F;
        float left = -boxWidth / 2.0F;
        float right = boxWidth / 2.0F;

        // Same two-pass recipe as the vanilla name tag: a dim, depth-test-free ghost pass so the bubble
        // survives being behind a block (just fainter, matching how an occluded name tag looks), then a
        // normal, fully depth-tested pass at full strength on top, which is all that remains once there's
        // a clear line of sight. The normal pass splits into four RenderTypes (opaque-back/shadow ring
        // and tail shadow, opaque-front/border ring and tail, translucent-back/panel, translucent-front/
        // corner accents - see the RenderType declarations for why). drawBubbleShapes fetches each
        // group's VertexConsumer itself and fully finishes writing to it before moving to the next: these
        // are ad-hoc RenderTypes backed by BufferSource's shared scratch buffer, so holding two such
        // consumers at once and interleaving writes between them ends the first one's building session
        // under the second - a real crash, not just wrong output (confirmed live: IllegalStateException:
        // Not building!, thrown from BufferBuilder).
        if (sightFactor != NOT_OVER_SHADERS) {
            drawBubbleShapes(
                    bufferSource,
                    SPEECH_BUBBLE_QUADS_SEE_THROUGH, SPEECH_BUBBLE_QUADS_SEE_THROUGH, SPEECH_BUBBLE_QUADS_SEE_THROUGH, SPEECH_BUBBLE_QUADS_SEE_THROUGH,
                    pose, font, lines, style, alpha * sightFactor, left, top, right, bottom, Font.DisplayMode.SEE_THROUGH
            );
            poseStack.popPose();
            return;
        }
        drawBubbleShapes(
                bufferSource,
                SPEECH_BUBBLE_QUADS_SEE_THROUGH, SPEECH_BUBBLE_QUADS_SEE_THROUGH, SPEECH_BUBBLE_QUADS_SEE_THROUGH, SPEECH_BUBBLE_QUADS_SEE_THROUGH,
                pose, font, lines, style, alpha * GHOST_ALPHA_FACTOR, left, top, right, bottom, Font.DisplayMode.SEE_THROUGH
        );
        drawBubbleShapes(
                bufferSource,
                SPEECH_BUBBLE_QUADS_OPAQUE, SPEECH_BUBBLE_QUADS_OPAQUE_FRONT, SPEECH_BUBBLE_QUADS, SPEECH_BUBBLE_QUADS_FRONT,
                pose, font, lines, style, alpha, left, top, right, bottom, Font.DisplayMode.NORMAL
        );

        poseStack.popPose();
    }

    private static Vec3 bubbleAnchor(Entity entity, float partialTick) {
        return entity.getPosition(partialTick).add(
                0.0D, CompanionBody.drawnHeightOf(entity) + HEIGHT_OFFSET + HealthBarTracker.nameTagLift(entity.getId()), 0.0D);
    }

    private static void drawBubbleShapes(
            MultiBufferSource.BufferSource bufferSource,
            RenderType opaqueBackType, RenderType opaqueFrontType, RenderType translucentBackType, RenderType translucentFrontType,
            Matrix4f pose, Font font,
            List<FormattedCharSequence> lines, BubbleStyle style, float alpha,
            float left, float top, float right, float bottom, Font.DisplayMode textMode
    ) {
        // Each group below is fetched, fully written, and never touched again before the next group is
        // fetched - see the note in renderBubble on why these can't be interleaved.

        // Back layer: shadow ring and tail shadow, meant to sit behind everything else anyway.
        VertexConsumer opaqueBackQuads = bufferSource.getBuffer(opaqueBackType);
        ring(
                opaqueBackQuads, pose,
                left - SHADOW_INSET, top - SHADOW_INSET, right + SHADOW_INSET, bottom + SHADOW_INSET,
                left - BORDER_INSET, top - BORDER_INSET, right + BORDER_INSET, bottom + BORDER_INSET,
                style.borderShadowColor(), alpha
        );
        // A flat width margin (the same trick the ring border/shadow use) doesn't translate cleanly to a
        // triangle: adding it to the half-width without also extending the triangle's own height span
        // widens it far more than it lengthens it, reading as a fatter, flatter wedge instead of a scaled
        // copy of the same point. A true drop shadow is the same shape, just offset - same half-width and
        // height as the main tail, shifted down by SHADOW_INSET so it still peeks out past the tip.
        triangle(
                opaqueBackQuads, pose,
                -TAIL_HALF_WIDTH, bottom + SHADOW_INSET,
                TAIL_HALF_WIDTH, bottom + SHADOW_INSET,
                0.0F, bottom + TAIL_HEIGHT + SHADOW_INSET,
                style.tailShadowColor(), alpha
        );

        // Front layer: border ring and tail, which overlap the shadow shapes above by design at the
        // corners and the tail's own base - polygon-offset (see SPEECH_BUBBLE_QUADS_OPAQUE_FRONT) lets
        // them win reliably there without a real position change.
        VertexConsumer opaqueFrontQuads = bufferSource.getBuffer(opaqueFrontType);
        ring(
                opaqueFrontQuads, pose,
                left - BORDER_INSET, top - BORDER_INSET, right + BORDER_INSET, bottom + BORDER_INSET,
                left, top, right, bottom,
                style.borderColor(), alpha
        );
        triangle(
                opaqueFrontQuads, pose,
                -TAIL_HALF_WIDTH, bottom,
                TAIL_HALF_WIDTH, bottom,
                0.0F, bottom + TAIL_HEIGHT,
                style.tailColor(), alpha
        );

        // Panel: a solid rectangle here would be invisible while the panel was opaque (fully covering it)
        // but would tint straight through a translucent panel instead of the actual world behind the
        // bubble, once the panel is meant to be see-through at all, which is why this stays separate from
        // the ring shapes above rather than reusing them as a solid backing rectangle.
        VertexConsumer translucentBackQuads = bufferSource.getBuffer(translucentBackType);
        quad(translucentBackQuads, pose, left, top, right, bottom, style.panelColor(), alpha);

        // Corner accents: same polygon-offset treatment as the border/tail above, since these overlap
        // the shadow ring by design at each corner.
        VertexConsumer translucentFrontQuads = bufferSource.getBuffer(translucentFrontType);
        corner(translucentFrontQuads, pose, left - BORDER_INSET, top - BORDER_INSET, style.cornerAccentColor(), alpha);
        corner(translucentFrontQuads, pose, right + BORDER_INSET, top - BORDER_INSET, style.cornerAccentColor(), alpha);
        corner(translucentFrontQuads, pose, left - BORDER_INSET, bottom + BORDER_INSET, style.cornerAccentColor(), alpha);
        corner(translucentFrontQuads, pose, right + BORDER_INSET, bottom + BORDER_INSET, style.cornerAccentColor(), alpha);

        float textY = top + PAD_Y;
        for (FormattedCharSequence wrapped : lines) {
            float textX = -(float) font.width(wrapped) / 2.0F;
            font.drawInBatch(wrapped, textX, textY, withAlpha(style.textColor(), alpha), false, pose, bufferSource, textMode, 0, FULL_BRIGHT);
            textY += font.lineHeight;
        }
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

    private static void ring(
            VertexConsumer buffer, Matrix4f pose,
            float outerLeft, float outerTop, float outerRight, float outerBottom,
            float innerLeft, float innerTop, float innerRight, float innerBottom,
            int color, float alpha
    ) {
        quad(buffer, pose, outerLeft, outerTop, outerRight, innerTop, color, alpha);
        quad(buffer, pose, outerLeft, innerBottom, outerRight, outerBottom, color, alpha);
        quad(buffer, pose, outerLeft, innerTop, innerLeft, innerBottom, color, alpha);
        quad(buffer, pose, innerRight, innerTop, outerRight, innerBottom, color, alpha);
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
