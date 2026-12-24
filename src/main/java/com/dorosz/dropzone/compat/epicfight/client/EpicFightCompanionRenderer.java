package com.dorosz.dropzone.compat.epicfight.client;

import com.dorosz.dropzone.client.render.CompanionRenderer;
import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.compat.epicfight.EpicFightCompanionPatch;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import javax.annotation.Nullable;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.mesh.HumanoidMesh;
import yesman.epicfight.client.renderer.patched.entity.PHumanoidRenderer;
import yesman.epicfight.client.renderer.patched.layer.PatchedItemInHandLayer;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.client.renderer.patched.layer.WearableItemLayer;

public final class EpicFightCompanionRenderer
        extends PHumanoidRenderer<CompanionEntity, EpicFightCompanionPatch, PlayerModel<CompanionEntity>, CompanionRenderer, HumanoidMesh> {

    public EpicFightCompanionRenderer(EntityRendererProvider.Context context, EntityType<?> entityType) {
        super(Meshes.BIPED, context, entityType);
        this.addPatchedLayerAlways(
                CompanionRenderer.VariantGatedLayer.class,
                new ArmorForTheMatchingBodyShape(new WearableItemLayer<>(Meshes.BIPED, false, context.getModelManager())));
        this.addPatchedLayerAlways(CompanionRenderer.SleepAwareItemInHandLayer.class, new HeldItemsUnlessAsleep());
    }

    @Override
    public void render(
            CompanionEntity companion, EpicFightCompanionPatch patch, CompanionRenderer usualRenderer,
            MultiBufferSource buffer, PoseStack poseStack, int packedLight, float partialTicks
    ) {
        usualRenderer.dressedFor(companion, () -> super.render(companion, patch, usualRenderer, buffer, poseStack, packedLight, partialTicks));
    }

    @Override
    public AssetAccessor<HumanoidMesh> getMeshProvider(EpicFightCompanionPatch patch) {
        return SkinLibrary.isSlim(patch.getOriginal()) ? Meshes.ALEX : Meshes.BIPED;
    }

    private static final class ArmorForTheMatchingBodyShape
            extends PatchedLayer<CompanionEntity, EpicFightCompanionPatch, PlayerModel<CompanionEntity>, CompanionRenderer.VariantGatedLayer> {
        private final WearableItemLayer<CompanionEntity, EpicFightCompanionPatch, PlayerModel<CompanionEntity>, HumanoidMesh> armor;

        ArmorForTheMatchingBodyShape(WearableItemLayer<CompanionEntity, EpicFightCompanionPatch, PlayerModel<CompanionEntity>, HumanoidMesh> armor) {
            this.armor = armor;
        }

        @Override
        protected void renderLayer(
                EpicFightCompanionPatch patch, CompanionEntity companion, @Nullable CompanionRenderer.VariantGatedLayer usualLayer,
                PoseStack poseStack, MultiBufferSource buffer, int packedLight, OpenMatrix4f[] poses,
                float bob, float yRot, float xRot, float partialTicks
        ) {
            if (usualLayer == null || !usualLayer.appliesTo(companion)) {
                return;
            }
            this.armor.renderLayer(companion, patch, usualLayer.gatedLayer(), poseStack, buffer, packedLight, poses, bob, yRot, xRot, partialTicks);
        }
    }

    private static final class HeldItemsUnlessAsleep
            extends PatchedItemInHandLayer<CompanionEntity, EpicFightCompanionPatch, PlayerModel<CompanionEntity>> {
        @Override
        protected void renderLayer(
                EpicFightCompanionPatch patch, CompanionEntity companion, RenderLayer<CompanionEntity, PlayerModel<CompanionEntity>> usualLayer,
                PoseStack poseStack, MultiBufferSource buffer, int packedLight, OpenMatrix4f[] poses,
                float bob, float yRot, float xRot, float partialTicks
        ) {
            if (companion.hasPose(Pose.SLEEPING)) {
                return;
            }
            super.renderLayer(patch, companion, usualLayer, poseStack, buffer, packedLight, poses, bob, yRot, xRot, partialTicks);
        }
    }
}
