package com.dorosz.dropzone.client.render;

import java.util.function.Predicate;

import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.entity.CompanionEntity;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Pose;

public class CompanionRenderer extends MobRenderer<CompanionEntity, PlayerModel<CompanionEntity>> {
    private final PlayerModel<CompanionEntity> classicModel;
    private final PlayerModel<CompanionEntity> slimModel;

    public CompanionRenderer(EntityRendererProvider.Context context) {
        super(context, new CompanionPlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.classicModel = this.getModel();
        this.classicModel.setAllVisible(true);
        this.slimModel = new CompanionPlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.slimModel.setAllVisible(true);

        HumanoidArmorLayer<CompanionEntity, PlayerModel<CompanionEntity>, HumanoidArmorModel<CompanionEntity>> classicArmor =
                new HumanoidArmorLayer<>(
                        this,
                        new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                        new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                        context.getModelManager()
                );
        HumanoidArmorLayer<CompanionEntity, PlayerModel<CompanionEntity>, HumanoidArmorModel<CompanionEntity>> slimArmor =
                new HumanoidArmorLayer<>(
                        this,
                        new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM_INNER_ARMOR)),
                        new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM_OUTER_ARMOR)),
                        context.getModelManager()
                );
        this.addLayer(new VariantGatedLayer(this, classicArmor, entity -> !SkinLibrary.isSlim(entity)));
        this.addLayer(new VariantGatedLayer(this, slimArmor, SkinLibrary::isSlim));
        this.addLayer(new SleepAwareItemInHandLayer(this, context.getItemInHandRenderer()));
    }

    @Override
    public void render(
            CompanionEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight
    ) {

        this.model = SkinLibrary.isSlim(entity) ? this.slimModel : this.classicModel;

        entity.setArmorRenderSpoofActive(true);
        try {
            super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
        } finally {
            entity.setArmorRenderSpoofActive(false);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(CompanionEntity entity) {
        return SkinLibrary.textureFor(entity);
    }

    private static final class SleepAwareItemInHandLayer extends ItemInHandLayer<CompanionEntity, PlayerModel<CompanionEntity>> {
        SleepAwareItemInHandLayer(RenderLayerParent<CompanionEntity, PlayerModel<CompanionEntity>> renderer, ItemInHandRenderer itemInHandRenderer) {
            super(renderer, itemInHandRenderer);
        }

        @Override
        public void render(
                PoseStack poseStack, MultiBufferSource buffer, int packedLight, CompanionEntity entity,
                float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch
        ) {
            if (entity.hasPose(Pose.SLEEPING)) {
                return;
            }
            super.render(poseStack, buffer, packedLight, entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
        }
    }

    private static final class VariantGatedLayer extends RenderLayer<CompanionEntity, PlayerModel<CompanionEntity>> {
        private final RenderLayer<CompanionEntity, PlayerModel<CompanionEntity>> delegate;
        private final Predicate<CompanionEntity> shouldRender;

        VariantGatedLayer(
                RenderLayerParent<CompanionEntity, PlayerModel<CompanionEntity>> renderer,
                RenderLayer<CompanionEntity, PlayerModel<CompanionEntity>> delegate,
                Predicate<CompanionEntity> shouldRender
        ) {
            super(renderer);
            this.delegate = delegate;
            this.shouldRender = shouldRender;
        }

        @Override
        public void render(
                PoseStack poseStack, MultiBufferSource buffer, int packedLight, CompanionEntity entity,
                float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch
        ) {
            if (this.shouldRender.test(entity)) {
                this.delegate.render(poseStack, buffer, packedLight, entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
            }
        }
    }
}
