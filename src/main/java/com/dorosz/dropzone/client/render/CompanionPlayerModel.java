package com.dorosz.dropzone.client.render;

import com.dorosz.dropzone.entity.CompanionEntity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

public final class CompanionPlayerModel extends PlayerModel<CompanionEntity> {

    public CompanionPlayerModel(ModelPart root, boolean slim) {
        super(root, slim);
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
