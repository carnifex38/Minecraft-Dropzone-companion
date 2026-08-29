package com.dorosz.dropzone.client.render;

import com.dorosz.dropzone.client.model.SpiderArmorModel;
import com.dorosz.dropzone.entity.SpiderCompanionEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

public final class SpiderArmorLayer extends RenderLayer<SpiderCompanionEntity, SpiderModel<SpiderCompanionEntity>> {
    private final SpiderArmorModel innerModel;
    private final SpiderArmorModel outerModel;
    private final TextureAtlas armorTrimAtlas;

    public SpiderArmorLayer(
            RenderLayerParent<SpiderCompanionEntity, SpiderModel<SpiderCompanionEntity>> renderer,
            SpiderArmorModel innerModel,
            SpiderArmorModel outerModel,
            ModelManager modelManager
    ) {
        super(renderer);
        this.innerModel = innerModel;
        this.outerModel = outerModel;
        this.armorTrimAtlas = modelManager.getAtlas(Sheets.ARMOR_TRIMS_SHEET);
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
        this.renderArmorPiece(
                poseStack, buffer, packedLight, companion, EquipmentSlot.CHEST,
                limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch
        );
        this.renderArmorPiece(
                poseStack, buffer, packedLight, companion, EquipmentSlot.LEGS,
                limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch
        );
        this.renderArmorPiece(
                poseStack, buffer, packedLight, companion, EquipmentSlot.FEET,
                limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch
        );
        this.renderArmorPiece(
                poseStack, buffer, packedLight, companion, EquipmentSlot.HEAD,
                limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch
        );
    }

    private void renderArmorPiece(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            SpiderCompanionEntity companion,
            EquipmentSlot slot,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        ItemStack itemStack = companion.getItemBySlot(slot);
        if (!(itemStack.getItem() instanceof ArmorItem armorItem) || armorItem.getEquipmentSlot() != slot) {
            return;
        }
        SpiderArmorModel model = slot == EquipmentSlot.LEGS ? this.innerModel : this.outerModel;
        model.copyTransforms(this.getParentModel());
        model.showArmorSlot(slot);
        IClientItemExtensions extensions = IClientItemExtensions.of(itemStack);
        extensions.setupModelAnimations(
                companion, itemStack, slot, model,
                limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch
        );
        Holder<ArmorMaterial> material = armorItem.getMaterial();
        int fallbackColor = extensions.getDefaultDyeColor(itemStack);
        for (int layerIndex = 0; layerIndex < material.value().layers().size(); layerIndex++) {
            ArmorMaterial.Layer layer = material.value().layers().get(layerIndex);
            int tint = extensions.getArmorLayerTintColor(itemStack, companion, layer, layerIndex, fallbackColor);
            if (tint != 0) {
                ResourceLocation texture = ClientHooks.getArmorTexture(
                        companion, itemStack, layer, slot == EquipmentSlot.LEGS, slot
                );
                this.renderModel(poseStack, buffer, packedLight, model, tint, texture);
            }
        }
        ArmorTrim trim = itemStack.get(DataComponents.TRIM);
        if (trim != null) {
            this.renderTrim(material, poseStack, buffer, packedLight, trim, model, slot == EquipmentSlot.LEGS);
        }
        if (itemStack.hasFoil()) {
            model.renderToBuffer(
                    poseStack,
                    buffer.getBuffer(RenderType.armorEntityGlint()),
                    packedLight,
                    OverlayTexture.NO_OVERLAY
            );
        }
    }

    private void renderModel(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            SpiderArmorModel model,
            int tint,
            ResourceLocation texture
    ) {
        VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.armorCutoutNoCull(texture));
        model.renderToBuffer(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY, tint);
    }

    private void renderTrim(
            Holder<ArmorMaterial> material,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            ArmorTrim trim,
            SpiderArmorModel model,
            boolean innerTexture
    ) {
        ResourceLocation texture = innerTexture ? trim.innerTexture(material) : trim.outerTexture(material);
        TextureAtlasSprite sprite = this.armorTrimAtlas.getSprite(texture);
        VertexConsumer vertexConsumer = sprite.wrap(
                buffer.getBuffer(Sheets.armorTrimsSheet(trim.pattern().value().decal()))
        );
        model.renderToBuffer(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY);
    }
}
