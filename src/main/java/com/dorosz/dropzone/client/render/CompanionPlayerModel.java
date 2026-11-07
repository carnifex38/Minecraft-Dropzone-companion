package com.dorosz.dropzone.client.render;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;

public final class CompanionPlayerModel extends PlayerModel<CompanionEntity> {
    private final boolean slimArms;
    @Nullable
    private CompanionEntity posedCompanion;

    public CompanionPlayerModel(ModelPart root, boolean slim) {
        super(root, slim);
        this.slimArms = slim;
    }

    @Override
    public void setupAnim(CompanionEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        CompanionPoseAnimator animator = CompanionPoseAnimators.current();
        if (animator.isPosing(entity)) {
            this.posedCompanion = entity;
            animator.poseModel(entity, this);
        } else {
            this.posedCompanion = null;
        }
    }

    public void clearPosedCompanion() {
        this.posedCompanion = null;
    }

    @Override
    public void translateToHand(HumanoidArm side, PoseStack poseStack) {
        CompanionEntity posed = this.posedCompanion;
        if (posed == null) {
            super.translateToHand(side, poseStack);
            return;
        }
        ModelPart arm = this.getArm(side);
        float slimShift = this.slimArms ? 0.5F * (side == HumanoidArm.RIGHT ? 1 : -1) : 0.0F;
        arm.x += slimShift;
        CompanionPoseAnimators.current().translateToHand(posed, arm, poseStack);
        arm.x -= slimShift;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.hat.copyFrom(this.head);
        this.leftSleeve.copyFrom(this.leftArm);
        this.rightSleeve.copyFrom(this.rightArm);
        this.leftPants.copyFrom(this.leftLeg);
        this.rightPants.copyFrom(this.rightLeg);
        this.jacket.copyFrom(this.body);
        super.renderToBuffer(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
