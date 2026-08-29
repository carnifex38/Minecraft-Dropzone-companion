package com.dorosz.dropzone.client.render;

import com.dorosz.dropzone.client.model.SpiderArmorModel;
import com.dorosz.dropzone.client.skin.SpiderTintTextureCache;
import com.dorosz.dropzone.entity.SpiderCompanionEntity;

import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.SpiderEyesLayer;
import net.minecraft.resources.ResourceLocation;

public final class SpiderCompanionRenderer extends MobRenderer<SpiderCompanionEntity, SpiderModel<SpiderCompanionEntity>> {
    public SpiderCompanionRenderer(EntityRendererProvider.Context context) {
        super(context, new SpiderModel<>(context.bakeLayer(ModelLayers.SPIDER)), 0.8F);
        this.addLayer(new SpiderArmorLayer(
                this,
                new SpiderArmorModel(context.bakeLayer(SpiderArmorModel.INNER_LAYER)),
                new SpiderArmorModel(context.bakeLayer(SpiderArmorModel.OUTER_LAYER)),
                context.getModelManager()
        ));
        this.addLayer(new SpiderEyesLayer<>(this));
        this.addLayer(new SpiderHeldItemLayer(this, context.getItemInHandRenderer()));
    }

    @Override
    protected float getFlipDegrees(SpiderCompanionEntity entity) {
        return 180.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(SpiderCompanionEntity entity) {
        return SpiderTintTextureCache.textureFor(entity);
    }
}
