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
 *
 * Companion Customization added real slim/classic model+skin switching, per-entity: this
 * renderer instance is reused sequentially for every CompanionEntity in a frame (confirmed via
 * decompiled EntityRenderDispatcher - one renderer per registered EntityType, not per entity), so
 * this.model gets REASSIGNED at the top of render() every call, picked fresh for whichever
 * companion is currently being drawn (SkinLibrary.isSlim(entity), resolved client-side from that
 * entity's own synced skin id - see CompanionEntity.getSkinId()'s own doc comment). Both the base
 * mesh and ItemInHandLayer pick this up for free (confirmed via decompiled source: both read the
 * live model fresh every call, nothing cached at construction time) - but HumanoidArmorLayer's own
 * inner/outer armor models are `private final`, baked once to one specific bake target, and real
 * vanilla slim vs. classic armor uses genuinely different geometry (ModelLayers.PLAYER_SLIM_*_ARMOR,
 * distinct from the classic pair). A single armor layer instance can never correctly serve both,
 * so this bakes TWO full HumanoidArmorLayer instances and wraps each in VariantGatedLayer (below) -
 * generalizing SleepAwareItemInHandLayer's own "conditionally no-op instead of delegating" shape
 * from one boolean condition to a Predicate.
 */
public class CompanionRenderer extends MobRenderer<CompanionEntity, PlayerModel<CompanionEntity>> {
    private final PlayerModel<CompanionEntity> classicModel;
    private final PlayerModel<CompanionEntity> slimModel;

    public CompanionRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.classicModel = this.getModel();
        this.classicModel.setAllVisible(true);
        this.slimModel = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.slimModel.setAllVisible(true);

        // Worn armor and held items are NOT automatic just from the base model/render pipeline
        // - verified by reading PlayerRenderer's own constructor directly, which explicitly
        // adds these same two layers (PlayerRenderer additionally adds a PLAYER-specific item
        // layer, PlayerItemInHandLayer, which is generically typed to AbstractClientPlayer and
        // can't be used for a non-Player entity - the plain ItemInHandLayer below is the
        // generic version most non-player mobs, e.g. zombies with a held item, actually use).
        // Without these, equipping the companion via CompanionMenu correctly updates its real
        // equipment data (confirmed working - the item shows up back in the menu, attribute
        // bonuses apply) but nothing ever draws it on the model itself.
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
        // Reassigned before super.render() so the base mesh AND every layer (each reads
        // getParentModel() live, never a cached reference - see this class's own doc comment)
        // pick up the right variant for THIS entity.
        this.model = SkinLibrary.isSlim(entity) ? this.slimModel : this.classicModel;
        // Companion Customization follow-up (per-armor-piece visual-only hide toggle) - brackets
        // ONLY this super.render() call (base mesh + both gated HumanoidArmorLayer instances +
        // SleepAwareItemInHandLayer, all three registered by this renderer - nothing else) with
        // the render-scoped getItemBySlot() spoof, in a try/finally so a hidden slot can never
        // get stuck hidden (or a mid-render exception leave the spoof active) past this one call.
        // See CompanionEntity.setArmorRenderSpoofActive()'s own doc comment for why this can't be
        // a permanent override instead - the equipment GUI reads the exact same getItemBySlot()
        // and must never see a spoofed-empty slot.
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

    /**
     * Companion Customization - delegates to a wrapped RenderLayer only when a
     * Predicate&lt;CompanionEntity&gt; matches the entity's CURRENT variant, re-evaluated live
     * every call. Needed because LivingEntityRenderer.render()'s own layer loop (a plain
     * unconditional for over this.layers, confirmed via decompiled source) has no built-in
     * per-layer gating of its own - generalizes SleepAwareItemInHandLayer's own "conditionally
     * no-op instead of delegating" shape from one boolean condition to a Predicate, rather than a
     * new pattern.
     */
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
