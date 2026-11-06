package com.dorosz.dropzone.client.render;

import com.dorosz.dropzone.entity.CompanionEntity;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;

public interface CompanionPoseAnimator {
    CompanionPoseAnimator NONE = new CompanionPoseAnimator() {
    };

    default void beginFrame(CompanionEntity companion, float partialTick) {
    }

    default boolean isPosing(CompanionEntity companion) {
        return false;
    }

    default void poseModel(CompanionEntity companion, PlayerModel<CompanionEntity> model) {
    }

    default void poseWholeBody(CompanionEntity companion, PoseStack poseStack) {
    }

    default void translateToHand(CompanionEntity companion, ModelPart arm, PoseStack poseStack) {
        arm.translateAndRotate(poseStack);
    }

    default void offsetHeldItem(CompanionEntity companion, HumanoidArm arm, PoseStack poseStack) {
    }

    default void orientHeldItem(CompanionEntity companion, HumanoidArm arm, PoseStack poseStack) {
    }
}
