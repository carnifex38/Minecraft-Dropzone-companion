package com.dorosz.dropzone.client.render;

import java.util.function.Predicate;

import com.dorosz.dropzone.client.healthbar.HealthBarTracker;
import com.dorosz.dropzone.client.overlay.CompanionNameTagsOverShaders;
import com.dorosz.dropzone.client.overlay.DrawnOverShaders;
import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.entity.CompanionEntity;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.client.ClientHooks;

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
        CompanionPoseAnimators.current().beginFrame(entity, partialTicks);
        this.dressedFor(entity, () -> super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight));
    }

    public void dressedFor(CompanionEntity entity, Runnable drawing) {
        this.model = SkinLibrary.isSlim(entity) ? this.slimModel : this.classicModel;
        entity.setArmorRenderSpoofActive(true);
        try {
            drawing.run();
        } finally {
            entity.setArmorRenderSpoofActive(false);
            if (this.model instanceof CompanionPlayerModel posedModel) {
                posedModel.clearPosedCompanion();
            }
        }
    }

    @Override
    protected void renderNameTag(
            CompanionEntity entity, Component displayName, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, float partialTick
    ) {
        if (DrawnOverShaders.isOn()) {
            if (ClientHooks.isNameplateInRenderDistance(entity, this.entityRenderDispatcher.distanceToSqr(entity))) {
                CompanionNameTagsOverShaders.drawLater(entity, displayName, packedLight);
            }
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0F, HealthBarTracker.nameTagLift(entity.getId()), 0.0F);
        super.renderNameTag(entity, displayName, poseStack, buffer, packedLight, partialTick);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(CompanionEntity entity) {
        return SkinLibrary.textureFor(entity);
    }

    @Override
    protected void setupRotations(CompanionEntity entity, PoseStack poseStack, float bob, float yBodyRot, float partialTick, float scale) {
        super.setupRotations(entity, poseStack, bob, yBodyRot, partialTick, scale);
        CompanionPoseAnimator animator = CompanionPoseAnimators.current();
        if (animator.isPosing(entity)) {
            animator.poseWholeBody(entity, poseStack);
        }
    }

    public static final class SleepAwareItemInHandLayer extends ItemInHandLayer<CompanionEntity, PlayerModel<CompanionEntity>> {
        private final ItemInHandRenderer heldItemRenderer;

        SleepAwareItemInHandLayer(RenderLayerParent<CompanionEntity, PlayerModel<CompanionEntity>> renderer, ItemInHandRenderer itemInHandRenderer) {
            super(renderer, itemInHandRenderer);
            this.heldItemRenderer = itemInHandRenderer;
        }

        @Override
        protected void renderArmWithItem(
                LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, HumanoidArm arm,
                PoseStack poseStack, MultiBufferSource buffer, int packedLight
        ) {
            CompanionPoseAnimator animator = CompanionPoseAnimators.current();
            if (stack.isEmpty() || !(entity instanceof CompanionEntity companion) || !animator.isPosing(companion)) {
                super.renderArmWithItem(entity, stack, displayContext, arm, poseStack, buffer, packedLight);
                return;
            }
            poseStack.pushPose();
            this.getParentModel().translateToHand(arm, poseStack);
            animator.offsetHeldItem(companion, arm, poseStack);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            boolean leftHand = arm == HumanoidArm.LEFT;
            poseStack.translate((leftHand ? -1 : 1) / 16.0F, 0.125F, -0.625F);
            animator.orientHeldItem(companion, arm, poseStack);
            this.heldItemRenderer.renderItem(entity, stack, displayContext, leftHand, poseStack, buffer, packedLight);
            poseStack.popPose();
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

    public static final class VariantGatedLayer extends RenderLayer<CompanionEntity, PlayerModel<CompanionEntity>> {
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

        public boolean appliesTo(CompanionEntity entity) {
            return this.shouldRender.test(entity);
        }

        public RenderLayer<CompanionEntity, PlayerModel<CompanionEntity>> gatedLayer() {
            return this.delegate;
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
