package com.dorosz.dropzone.client.render;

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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Pose;

/**
 * Renders the companion using the actual player model + a player skin texture, rather than
 * a generic mob model. This is deliberate, not just a placeholder choice:
 *   - It fixes a real bug where HumanoidModel (mob geometry) + a legacy 64x32 mob texture
 *     left the left arm/leg transparent - PlayerModel's mesh expects a 64x64 skin layout
 *     with distinct left/right-side UV regions, so model and texture format must match.
 *   - It's the right foundation for a swappable/customizable companion skin later (default
 *     Steve skin for now; swapping in a real player's skin or a custom uploaded one is a
 *     texture-source change, not a model change).
 *
 * Note: this does NOT by itself make the companion count as a "player" to combat/animation
 * mods like Epic Fight or Better Combat - those mods key their custom animation systems off
 * their own entity/capability checks (Epic Fight in particular targets the real Player entity
 * and has a separate opt-in "mob patch" system for third-party mobs). Matching the player
 * model/skin gets us visual parity and skin customization; deeper animation-mod compatibility
 * is a separate integration to evaluate later against each mod's actual API.
 */
public class CompanionRenderer extends MobRenderer<CompanionEntity, PlayerModel<CompanionEntity>> {
    // NOT DefaultPlayerSkin.getDefaultTexture() - that returns DEFAULT_SKINS[6], which is
    // (per the real 1.21.1 source) the SLIM steve.png, while we bake the WIDE ModelLayers.PLAYER
    // mesh below. Slim-texture + wide-geometry samples outside the painted arm region, which is
    // what caused the transparent "holes" at the arm/shoulder seams. Use the wide variant to match.
    private static final ResourceLocation TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    public CompanionRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.getModel().setAllVisible(true);

        // Worn armor and held items are NOT automatic just from the base model/render pipeline
        // - verified by reading PlayerRenderer's own constructor directly, which explicitly
        // adds these same two layers (PlayerRenderer additionally adds a PLAYER-specific item
        // layer, PlayerItemInHandLayer, which is generically typed to AbstractClientPlayer and
        // can't be used for a non-Player entity - the plain ItemInHandLayer below is the
        // generic version most non-player mobs, e.g. zombies with a held item, actually use).
        // Without these, equipping the companion via CompanionMenu correctly updates its real
        // equipment data (confirmed working - the item shows up back in the menu, attribute
        // bonuses apply) but nothing ever draws it on the model itself.
        this.addLayer(new HumanoidArmorLayer<>(
                this,
                new HumanoidArmorModel(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()
        ));
        this.addLayer(new SleepAwareItemInHandLayer(this, context.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(CompanionEntity entity) {
        return TEXTURE;
    }

    /**
     * M4 (Idle Base Life) surfaced a real gap in vanilla's own layer system, not something we're
     * working around incorrectly: once a companion sleeps in a bed, LivingEntityRenderer itself
     * correctly rotates the WHOLE model to lie flat (derived from the bed's own facing via
     * getBedOrientation(), confirmed via decompiled source - nothing to fix there). But
     * HumanoidModel.setupAnim() has no Pose.SLEEPING case at all, so the arm model parts keep
     * their normal "holding an item out in front while standing" angle - and neither
     * ItemInHandLayer nor even the Player-specific PlayerItemInHandLayer (checked both directly)
     * ever guards against this combination, because vanilla itself never has a Mob-type entity
     * both hold a rendered item AND enter Pose.SLEEPING at the same time. Result: once the whole
     * body is rotated to lie down, that unrotated "held forward" arm angle now points straight up
     * through the ceiling instead of forward - exactly the sword-sticking-out-of-the-bed look
     * Peter reported. Simplest correct fix: skip the item render entirely while sleeping, the
     * same way a real player never appears to be gripping a weapon while asleep in vanilla.
     */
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
}
