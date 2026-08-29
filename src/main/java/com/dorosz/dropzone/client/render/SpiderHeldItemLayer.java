package com.dorosz.dropzone.client.render;

import com.dorosz.dropzone.entity.SpiderCompanionEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class SpiderHeldItemLayer extends RenderLayer<SpiderCompanionEntity, SpiderModel<SpiderCompanionEntity>> {
    private static final float ITEM_SCALE = 1.6F;
    private static final float ITEM_HEIGHT_OFFSET = -0.35F;
    private static final float LEG_GRIP_DISTANCE = 0.7F;

    private final ItemInHandRenderer itemInHandRenderer;

    public SpiderHeldItemLayer(
            RenderLayerParent<SpiderCompanionEntity, SpiderModel<SpiderCompanionEntity>> renderer,
            ItemInHandRenderer itemInHandRenderer
    ) {
        super(renderer);
        this.itemInHandRenderer = itemInHandRenderer;
    }

    @Override
    public void render(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            SpiderCompanionEntity companion,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        this.renderFrontLegItem(
                poseStack, buffer, packedLight, companion, companion.getMainHandItem(), "right_front_leg", -LEG_GRIP_DISTANCE, false
        );
        this.renderFrontLegItem(
                poseStack, buffer, packedLight, companion, companion.getOffhandItem(), "left_front_leg", LEG_GRIP_DISTANCE, true
        );
    }

    private void renderFrontLegItem(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            SpiderCompanionEntity companion,
            ItemStack item,
            String legName,
            float gripDistance,
            boolean leftLeg
    ) {
        if (item.isEmpty()) {
            return;
        }
        ModelPart leg = this.getParentModel().root().getChild(legName);
        poseStack.pushPose();
        poseStack.translate(0.0F, ITEM_HEIGHT_OFFSET, 0.0F);
        leg.translateAndRotate(poseStack);
        poseStack.translate(gripDistance, 0.0F, 0.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(leftLeg ? 90.0F : -90.0F));
        poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
        this.itemInHandRenderer.renderItem(
                companion, item, ItemDisplayContext.GROUND, leftLeg, poseStack, buffer, packedLight
        );
        poseStack.popPose();
    }
}
