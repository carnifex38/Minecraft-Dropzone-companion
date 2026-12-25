package com.dorosz.dropzone.client.overlay;

import com.dorosz.dropzone.client.healthbar.HealthBarConfig;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;

import org.joml.Matrix4fStack;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class DrawnOverShaders {
    public static final float ALPHA_FACTOR_BEHIND_A_BLOCK = 0.35F;

    private DrawnOverShaders() {}

    public static boolean isOn() {
        return HealthBarConfig.OVER_SHADER_PACKS.get().drawsOverThePicture(ShaderPackInUse.now());
    }

    public static RenderLevelStageEvent.Stage stage() {
        return isOn() ? RenderLevelStageEvent.Stage.AFTER_LEVEL : RenderLevelStageEvent.Stage.AFTER_ENTITIES;
    }

    public static boolean isTheStageAfterTheShaderPack(RenderLevelStageEvent event) {
        return event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL;
    }

    public static PoseStack begin(RenderLevelStageEvent event) {
        if (!isTheStageAfterTheShaderPack(event)) {
            return event.getPoseStack();
        }
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.mul(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        return new PoseStack();
    }

    public static void end(RenderLevelStageEvent event) {
        if (!isTheStageAfterTheShaderPack(event)) {
            return;
        }
        RenderSystem.getModelViewStack().popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    public static float alphaFactorAt(ClientLevel level, Camera camera, Vec3 point) {
        return isInPlainSight(level, camera, point) ? 1.0F : ALPHA_FACTOR_BEHIND_A_BLOCK;
    }

    public static boolean isInPlainSight(ClientLevel level, Camera camera, Vec3 point) {
        ClipContext sightLine = new ClipContext(
                camera.getPosition(), point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty());
        return level.clip(sightLine).getType() == HitResult.Type.MISS;
    }
}
