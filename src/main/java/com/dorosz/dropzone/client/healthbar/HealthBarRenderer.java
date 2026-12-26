package com.dorosz.dropzone.client.healthbar;

import com.dorosz.dropzone.client.overlay.DrawnOverShaders;
import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.compat.SpellcastingIntegration;
import com.dorosz.dropzone.entity.CompanionBody;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.StaminaStrip;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import org.joml.Matrix4f;

import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class HealthBarRenderer {
    private static final float RENDER_SCALE = HealthBarLayout.UNIT;
    private static final float BAR_WIDTH = HealthBarLayout.BAR_WIDTH;
    private static final float BORDER = HealthBarLayout.BORDER;
    private static final float LEFT = HealthBarLayout.LEFT;
    private static final float RIGHT = HealthBarLayout.RIGHT;
    private static final float STRIP_BOTTOM = HealthBarLayout.STRIP_BOTTOM;
    private static final float STRIP_TOP = HealthBarLayout.STRIP_TOP;
    private static final float BAR_BOTTOM = HealthBarLayout.BAR_BOTTOM;
    private static final float BAR_TOP = HealthBarLayout.BAR_TOP;
    private static final double FULL_ALPHA_DISTANCE = 24.0D;
    private static final double MAX_DISTANCE = 32.0D;
    private static final float GHOST_ALPHA_FACTOR = 0.35F;
    private static final float MIN_VISIBLE_ALPHA = 0.01F;
    private static final float NAME_TAG_LIFT = HealthBarLayout.nameTagLift();

    private static final RenderType BACK_QUADS = RenderType.create(
            "dropzone_health_bar_back",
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

    private static final RenderType FRONT_QUADS = RenderType.create(
            "dropzone_health_bar_front",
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

    private static final RenderType SEE_THROUGH_QUADS = RenderType.create(
            "dropzone_health_bar_see_through",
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

    private static final RenderType[] PASS_TYPES = {SEE_THROUGH_QUADS, BACK_QUADS, FRONT_QUADS};
    private static final int SEE_THROUGH_PASS = 0;
    private static final int BACK_PASS = 1;
    private static final int OVER_SHADERS_PASS = 3;
    private static final List<CompanionEntity> VISIBLE = new ArrayList<>();

    private HealthBarRenderer() {}

    public static void forgetDrawnCompanions() {
        VISIBLE.clear();
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != DrawnOverShaders.stage()) {
            return;
        }
        HealthBarDisplay mode = HealthBarConfig.DISPLAY.get();
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Camera camera = minecraft.gameRenderer.getMainCamera();
        if (mode == HealthBarDisplay.OFF || level == null || !camera.isInitialized() || minecraft.options.hideGui) {
            HealthBarTracker.clearNameTagLifts();
            return;
        }
        boolean showsStamina = HealthBarConfig.EPIC_FIGHT_STAMINA_STRIP.get();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        long nowMs = Util.getMillis();
        Vec3 camPos = camera.getPosition();

        VISIBLE.clear();
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof CompanionEntity companion)) {
                continue;
            }
            HealthBarVisibility state = HealthBarTracker.stateFor(companion.getId());
            boolean suppressed = companion.isInvisible() || companion.hasPose(Pose.SLEEPING) || !companion.isAlive();
            state.update(nowMs, companion.getHealth(), companion.getMaxHealth(), companion.isEngaged(), mode, suppressed);
            state.updateStamina(nowMs, showsStamina ? companion.getStaminaPercent() : StaminaStrip.NO_STAMINA_PERCENT);

            double distance = companion.getPosition(partialTick).distanceTo(camPos);
            float distanceFade = (float) Mth.clamp((MAX_DISTANCE - distance) / (MAX_DISTANCE - FULL_ALPHA_DISTANCE), 0.0D, 1.0D);
            float alpha = state.alpha() * distanceFade;
            boolean shown = alpha > MIN_VISIBLE_ALPHA;
            state.show(shown ? alpha : 0.0F, shown ? NAME_TAG_LIFT * alpha : 0.0F);
            if (shown) {
                VISIBLE.add(companion);
            }
        }
        if (VISIBLE.isEmpty()) {
            return;
        }

        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
        PoseStack poseStack = DrawnOverShaders.begin(event);
        if (DrawnOverShaders.isTheStageAfterTheShaderPack(event)) {
            VertexConsumer quads = bufferSource.getBuffer(SEE_THROUGH_QUADS);
            for (int i = 0; i < VISIBLE.size(); i++) {
                drawBar(poseStack, camera, quads, VISIBLE.get(i), OVER_SHADERS_PASS, partialTick);
            }
            bufferSource.endBatch();
            DrawnOverShaders.end(event);
            return;
        }
        for (int pass = 0; pass < PASS_TYPES.length; pass++) {
            VertexConsumer quads = bufferSource.getBuffer(PASS_TYPES[pass]);
            for (int i = 0; i < VISIBLE.size(); i++) {
                drawBar(poseStack, camera, quads, VISIBLE.get(i), pass, partialTick);
            }
        }
        bufferSource.endBatch();
    }

    private static void drawBar(
            PoseStack poseStack, Camera camera, VertexConsumer quads, CompanionEntity companion, int pass, float partialTick
    ) {
        HealthBarVisibility state = HealthBarTracker.stateFor(companion.getId());
        float alpha = state.shownAlpha();
        Vec3 position = companion.getPosition(partialTick);
        Vec3 camPos = camera.getPosition();
        int manaPercent = companion.getManaPercent();
        float manaFraction = manaPercent == SpellcastingIntegration.NO_MANA_PERCENT ? -1.0F : manaPercent / 100.0F;

        Vec3 origin = position.add(0.0D, CompanionBody.DRAWN_FIGURE_HEIGHT + HealthBarLayout.originAboveFigureHeight(), 0.0D);
        poseStack.pushPose();
        poseStack.translate(origin.x - camPos.x, origin.y - camPos.y, origin.z - camPos.z);
        poseStack.mulPose(camera.rotation());
        poseStack.scale(RENDER_SCALE, -RENDER_SCALE, RENDER_SCALE);
        Matrix4f pose = poseStack.last().pose();

        boolean hasMana = manaFraction >= 0.0F;
        float staminaAlpha = alpha * state.staminaAlpha();
        switch (pass) {
            case SEE_THROUGH_PASS -> {
                drawBackShapes(quads, pose, hasMana, alpha * GHOST_ALPHA_FACTOR);
                drawStaminaBackShapes(quads, pose, hasMana, staminaAlpha * GHOST_ALPHA_FACTOR);
                drawFrontShapes(quads, pose, state, manaFraction, alpha * GHOST_ALPHA_FACTOR);
                drawStaminaFill(quads, pose, hasMana, state.staminaFraction(), staminaAlpha * GHOST_ALPHA_FACTOR);
            }
            case OVER_SHADERS_PASS -> {
                float sightFactor = DrawnOverShaders.alphaFactorAt(Minecraft.getInstance().level, camera, origin);
                drawBackShapes(quads, pose, hasMana, alpha * sightFactor);
                drawStaminaBackShapes(quads, pose, hasMana, staminaAlpha * sightFactor);
                drawFrontShapes(quads, pose, state, manaFraction, alpha * sightFactor);
                drawStaminaFill(quads, pose, hasMana, state.staminaFraction(), staminaAlpha * sightFactor);
            }
            case BACK_PASS -> {
                drawBackShapes(quads, pose, hasMana, alpha);
                drawStaminaBackShapes(quads, pose, hasMana, staminaAlpha);
            }
            default -> {
                drawFrontShapes(quads, pose, state, manaFraction, alpha);
                drawStaminaFill(quads, pose, hasMana, state.staminaFraction(), staminaAlpha);
            }
        }

        poseStack.popPose();
    }

    private static void drawBackShapes(VertexConsumer quads, Matrix4f pose, boolean hasMana, float alpha) {
        ring(quads, pose, LEFT - BORDER, BAR_TOP - BORDER, RIGHT + BORDER, BAR_BOTTOM + BORDER, LEFT, BAR_TOP, RIGHT, BAR_BOTTOM, HealthBarPalette.BORDER, alpha);
        quad(quads, pose, LEFT, BAR_TOP, RIGHT, BAR_BOTTOM, HealthBarPalette.TRACK, alpha);
        if (hasMana) {
            ring(quads, pose, LEFT - BORDER, STRIP_TOP - BORDER, RIGHT + BORDER, STRIP_BOTTOM + BORDER, LEFT, STRIP_TOP, RIGHT, STRIP_BOTTOM, HealthBarPalette.BORDER, alpha);
            quad(quads, pose, LEFT, STRIP_TOP, RIGHT, STRIP_BOTTOM, HealthBarPalette.TRACK, alpha);
        }
    }

    private static void drawFrontShapes(VertexConsumer quads, Matrix4f pose, HealthBarVisibility state, float manaFraction, float alpha) {
        float fillEnd = LEFT + BAR_WIDTH * state.fraction();
        float ghostEnd = LEFT + BAR_WIDTH * state.ghostFraction();
        if (ghostEnd > fillEnd) {
            quad(quads, pose, fillEnd, BAR_TOP, ghostEnd, BAR_BOTTOM, HealthBarPalette.RECENT_DAMAGE, alpha);
        }
        quad(quads, pose, LEFT, BAR_TOP, fillEnd, BAR_BOTTOM, HealthBarPalette.fill(state.fraction()), alpha);
        if (manaFraction >= 0.0F) {
            quad(quads, pose, LEFT, STRIP_TOP, LEFT + BAR_WIDTH * manaFraction, STRIP_BOTTOM, HealthBarPalette.MANA, alpha);
        }
    }

    private static void drawStaminaBackShapes(VertexConsumer quads, Matrix4f pose, boolean underAManaStrip, float alpha) {
        if (alpha <= MIN_VISIBLE_ALPHA) {
            return;
        }
        float top = HealthBarLayout.staminaStripTop(underAManaStrip);
        float bottom = HealthBarLayout.staminaStripBottom(underAManaStrip);
        float outerTop = underAManaStrip ? top : top - BORDER;
        ring(quads, pose, LEFT - BORDER, outerTop, RIGHT + BORDER, bottom + BORDER, LEFT, top, RIGHT, bottom, HealthBarPalette.BORDER, alpha);
        quad(quads, pose, LEFT, top, RIGHT, bottom, HealthBarPalette.TRACK, alpha);
    }

    private static void drawStaminaFill(VertexConsumer quads, Matrix4f pose, boolean underAManaStrip, float fraction, float alpha) {
        if (alpha <= MIN_VISIBLE_ALPHA) {
            return;
        }
        quad(quads, pose, LEFT, HealthBarLayout.staminaStripTop(underAManaStrip), LEFT + BAR_WIDTH * fraction,
                HealthBarLayout.staminaStripBottom(underAManaStrip), HealthBarPalette.stamina(fraction), alpha);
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

    private static void quad(VertexConsumer buffer, Matrix4f pose, float x0, float y0, float x1, float y1, int color, float alpha) {
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;
        float a = ((color >>> 24) & 0xFF) / 255.0F * alpha;
        buffer.addVertex(pose, x0, y0, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(pose, x0, y1, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(pose, x1, y1, 0.0F).setColor(r, g, b, a);
        buffer.addVertex(pose, x1, y0, 0.0F).setColor(r, g, b, a);
    }
}
