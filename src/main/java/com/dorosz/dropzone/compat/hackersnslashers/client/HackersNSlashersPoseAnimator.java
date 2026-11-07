package com.dorosz.dropzone.compat.hackersnslashers.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.client.render.CompanionPoseAnimator;
import com.dorosz.dropzone.client.render.CompanionPoseAnimators;
import com.dorosz.dropzone.compat.hackersnslashers.HackersNSlashersCombatBridge;
import com.dorosz.dropzone.compat.hackersnslashers.HackersNSlashersIntegration;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.util.RenderUtil;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.AnimationStack;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.SpeedModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;

import net.dndats.hackersandslashers.client.animations.ClientMobAnimationManager;
import net.dndats.hackersandslashers.datapacks.enums.WeaponStyle;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.models.MoveDefinition;
import net.dndats.hackersandslashers.datapacks.models.MovesetActionData;
import net.dndats.hackersandslashers.datapacks.models.StancesData;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class HackersNSlashersPoseAnimator implements CompanionPoseAnimator {
    private static final String HNS_NAMESPACE = "hackersandslashers";
    private static final ResourceLocation NEUTRAL_POSE = ResourceLocation.fromNamespaceAndPath(HNS_NAMESPACE, "idle");
    private static final int POSE_LAYER_PRIORITY = 1000;
    private static final int ATTACK_LAYER_PRIORITY = 1500;
    private static final int STANCE_FADE_TICKS = 5;
    private static final int CHARGE_FADE_TICKS = 3;
    private static final long CHARGE_MS = 600L;
    private static final float EMOTE_CHARGE_SPEED = 1.0F;
    private static final float KEYFRAMED_CHARGE_SPEED = 1.65F;
    private static final float MAX_TORSO_AIM_YAW = (float) Math.toRadians(25.0D);
    private static final float MOVING_ENTER_SPEED = 0.06F;
    private static final float MOVING_LEAVE_SPEED = 0.02F;

    private static final class BowAimModifier extends AbstractModifier {
        boolean enabled;
        float yawRadians;
        float pitchRadians;

        @Override
        public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            bone = super.get3DTransform(bone);
            if (!this.enabled) {
                return bone;
            }
            switch (bone.getName()) {
                case "body" -> bone.rotY += this.yawRadians * 0.25F;
                case "torso" -> bone.rotY += Mth.clamp(this.yawRadians * 0.35F, -MAX_TORSO_AIM_YAW, MAX_TORSO_AIM_YAW);
                case "right_arm" -> {
                    bone.rotX += this.pitchRadians;
                    bone.rotY += this.yawRadians;
                    bone.setPosZ(bone.getPosZ() + this.yawRadians * 3.0F);
                    bone.rotZ -= this.pitchRadians * 0.4F;
                }
                case "left_arm" -> {
                    bone.rotX += this.pitchRadians;
                    bone.rotY += this.yawRadians * 1.2F;
                    bone.setPosZ(bone.getPosZ() - this.yawRadians * 3.0F);
                    bone.rotZ += this.pitchRadians * 0.4F;
                }
                default -> {
                }
            }
            return bone;
        }
    }

    private static final class Playback {
        final PlayerAnimationController attack;
        final PlayerAnimationController pose;
        final AnimationStack stack = new AnimationStack();
        final SpeedModifier speed = new SpeedModifier(1.0F);
        final BowAimModifier aim = new BowAimModifier();
        boolean drawingBow;
        final Map<String, PlayerAnimBone> bones = new HashMap<>();
        @Nullable
        ResourceLocation moveId;
        long hnsClockMs;
        boolean drivesHnsClock;
        @Nullable
        ResourceLocation pendingSwing;
        float pendingSwingSpeed = 1.0F;
        @Nullable
        ResourceLocation stance;
        ItemStack stanceWeapon = ItemStack.EMPTY;
        boolean moving;

        Playback(AbstractClientPlayer viewer) {
            this.attack = new PlayerAnimationController(viewer,
                    (controller, data, setter) -> controller.isActive() ? PlayState.CONTINUE : PlayState.STOP);
            this.attack.addModifierLast(this.speed);
            this.pose = new PlayerAnimationController(viewer, (controller, data, setter) -> PlayState.CONTINUE);
            this.pose.addModifierLast(this.aim);
            this.stack.addAnimLayer(POSE_LAYER_PRIORITY, this.pose);
            this.stack.addAnimLayer(ATTACK_LAYER_PRIORITY, this.attack);
        }

        PlayerAnimBone bone(String name) {
            return this.bones.computeIfAbsent(name, PlayerAnimBone::new);
        }
    }

    private final Map<CompanionEntity, Playback> playbacks = new WeakHashMap<>();
    private volatile boolean disabled;

    private HackersNSlashersPoseAnimator() {
    }

    public static HackersNSlashersPoseAnimator create() {
        PlayerAnimResources.getAnimations();
        ClientMobAnimationManager.class.getName();
        HackersNSlashersPoseAnimator animator = new HackersNSlashersPoseAnimator();
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, animator::onClientTick);
        return animator;
    }

    private void onClientTick(ClientTickEvent.Post event) {
        if (this.disabled || Minecraft.getInstance().isPaused()) {
            return;
        }
        try {
            float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            AbstractClientPlayer viewer = Minecraft.getInstance().player;
            boolean stancesOn = stancesEnabled();
            Iterator<Map.Entry<CompanionEntity, Playback>> entries = this.playbacks.entrySet().iterator();
            while (entries.hasNext()) {
                Map.Entry<CompanionEntity, Playback> entry = entries.next();
                CompanionEntity companion = entry.getKey();
                Playback playback = entry.getValue();
                if (companion == null || companion.isRemoved() || playback.attack.getPlayer() != viewer) {
                    entries.remove();
                    continue;
                }
                this.updateStance(companion, playback, stancesOn);
                playback.stack.tick(new AnimationData(horizontalSpeed(companion), partialTick));
            }
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    @Override
    public void beginFrame(CompanionEntity companion, float partialTick) {
        if (this.disabled) {
            return;
        }
        try {
            Playback playback = this.playbackFor(companion);
            if (playback == null) {
                return;
            }
            this.followScheduledAttack(companion, playback, partialTick);
            updateAim(companion, playback, partialTick);
            playback.stack.setupAnim(new AnimationData(horizontalSpeed(companion), partialTick));
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    private static void updateAim(CompanionEntity companion, Playback playback, float partialTick) {
        BowAimModifier aim = playback.aim;
        aim.enabled = playback.drawingBow;
        if (aim.enabled) {
            float bodyYaw = Mth.rotLerp(partialTick, companion.yBodyRotO, companion.yBodyRot);
            float headYaw = Mth.rotLerp(partialTick, companion.yHeadRotO, companion.yHeadRot);
            aim.yawRadians = (float) Math.toRadians(Mth.wrapDegrees(headYaw - bodyYaw));
            aim.pitchRadians = (float) Math.toRadians(Mth.lerp(partialTick, companion.xRotO, companion.getXRot()));
        }
    }

    private static boolean stancesEnabled() {
        try {
            return CompanionCombat.integration().animatedAttacksAvailable();
        } catch (IllegalStateException configNotLoaded) {
            return false;
        }
    }

    private void updateStance(CompanionEntity companion, Playback playback, boolean stancesOn) {
        float walkSpeed = companion.walkAnimation.speed();
        playback.moving = playback.moving ? walkSpeed > MOVING_LEAVE_SPEED : walkSpeed > MOVING_ENTER_SPEED;
        ItemStack weapon = companion.getMainHandItem();
        ResourceLocation target = stancesOn ? stanceFor(companion, weapon, playback.moving) : NEUTRAL_POSE;
        playback.drawingBow = !NEUTRAL_POSE.equals(target) && isDrawingBow(companion, weapon);
        boolean weaponChanged = !ItemStack.isSameItem(playback.stanceWeapon, weapon);
        if (!weaponChanged && target.equals(playback.stance)) {
            return;
        }
        playback.stanceWeapon = weapon.copy();
        playback.stance = target;
        boolean replaced = playback.pose.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(STANCE_FADE_TICKS, EasingType.EASE_IN_OUT_QUAD), target);
        if (!replaced) {
            playback.pose.stop();
        }
    }

    private static boolean isBow(ItemStack weapon) {
        return weapon.getItem() instanceof BowItem && HackersNSlashersCombatBridge.styleOf(weapon) == WeaponStyle.BOW;
    }

    private static boolean isDrawingBow(CompanionEntity companion, ItemStack weapon) {
        return companion.isUsingItem() && companion.getUsedItemHand() == InteractionHand.MAIN_HAND && isBow(weapon);
    }

    private static ResourceLocation stanceFor(CompanionEntity companion, ItemStack weapon, boolean moving) {
        if (weapon.isEmpty() || !canHoldStance(companion)) {
            return NEUTRAL_POSE;
        }
        boolean bow = isBow(weapon);
        boolean drawing = isDrawingBow(companion, weapon);
        if (bow ? companion.isLeftHanded() || (companion.isUsingItem() && !drawing) : !companion.wieldsMeleeWeapon() || companion.isUsingItem()) {
            return NEUTRAL_POSE;
        }
        StancesData stances = ItemHelper.getStances(weapon);
        if (stances == null) {
            return NEUTRAL_POSE;
        }
        String animation = drawing
                ? stances.getOnItemUse(null)
                : companion.isSprinting() ? stances.getOnSprint(null) : moving ? stances.getOnWalk(null) : stances.getOnIdle(null);
        if (animation == null) {
            return NEUTRAL_POSE;
        }
        ResourceLocation location = animation.contains(":")
                ? ResourceLocation.tryParse(animation)
                : ResourceLocation.fromNamespaceAndPath(HNS_NAMESPACE, animation);
        return location != null && PlayerAnimResources.hasAnimation(location) ? location : NEUTRAL_POSE;
    }

    private static boolean canHoldStance(CompanionEntity companion) {
        return companion.isAlive()
                && !companion.isDeadOrDying()
                && !companion.isSleeping()
                && companion.getPose() == Pose.STANDING
                && !companion.isPassenger()
                && !companion.swinging;
    }

    private void followScheduledAttack(CompanionEntity companion, Playback playback, float partialTick) {
        ClientMobAnimationManager.MobAnimationInfo attack = ClientMobAnimationManager.getAttackInfo(companion);
        if (!attack.state.isStarted()) {
            if (playback.drivesHnsClock) {
                playback.drivesHnsClock = false;
                playback.moveId = null;
                playback.pendingSwing = null;
                playback.attack.stop();
            }
            return;
        }
        ResourceLocation moveId = attack.animationId;
        boolean freshSwing = moveId != null
                && (!moveId.equals(playback.moveId) || attack.state.getAccumulatedTime() < playback.hnsClockMs);
        if (freshSwing) {
            playback.moveId = moveId;
            playback.hnsClockMs = 0L;
            playback.pendingSwing = null;
            ResourceLocation animation = playerAnimationOf(moveId);
            if (animation != null) {
                float swingSpeed = Float.isFinite(attack.speed) && attack.speed > 0.0F ? attack.speed : 1.0F;
                if (isPowerMove(moveId)) {
                    ResourceLocation charge = chargeAnimationOf(companion);
                    playback.pendingSwing = animation;
                    playback.pendingSwingSpeed = swingSpeed;
                    if (charge != null) {
                        playback.speed.speed = chargeSpeedOf(charge);
                        playback.attack.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(CHARGE_FADE_TICKS, EasingType.EASE_IN_CUBIC), charge);
                    } else {
                        playback.attack.stop();
                    }
                } else {
                    playback.speed.speed = swingSpeed;
                    playback.attack.triggerAnimation(animation);
                }
                playback.drivesHnsClock = true;
            } else {
                playback.attack.stop();
                playback.drivesHnsClock = false;
            }
        }
        if (playback.drivesHnsClock) {
            attack.state.updateTime(companion.tickCount + partialTick, attack.speed);
            playback.hnsClockMs = attack.state.getAccumulatedTime();
            if (playback.pendingSwing != null) {
                if (playback.hnsClockMs >= CHARGE_MS) {
                    playback.speed.speed = playback.pendingSwingSpeed;
                    playback.attack.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(CHARGE_FADE_TICKS, EasingType.EASE_IN_CUBIC), playback.pendingSwing);
                    playback.pendingSwing = null;
                }
            } else if (!playback.attack.isActive()) {
                attack.state.stop();
                playback.drivesHnsClock = false;
            }
        }
    }

    private static boolean isPowerMove(ResourceLocation moveId) {
        return Dropzone.MODID.equals(moveId.getNamespace()) && moveId.getPath().startsWith(HackersNSlashersIntegration.POWER_MOVE_PATH_PREFIX);
    }

    private static float chargeSpeedOf(ResourceLocation charge) {
        return charge.getPath().startsWith("charge_") ? EMOTE_CHARGE_SPEED : KEYFRAMED_CHARGE_SPEED;
    }

    @Nullable
    private static ResourceLocation chargeAnimationOf(CompanionEntity companion) {
        ItemStack weapon = companion.getMainHandItem();
        if (weapon.isEmpty()) {
            return null;
        }
        WeaponStatOverride preset = ItemHelper.resolvePresetStats(weapon);
        if (preset == null || preset.moveset == null) {
            return null;
        }
        MovesetActionData attacks = preset.moveset.actions.get(HackersNSlashersCombatBridge.ATTACK_EVENT);
        if (attacks == null) {
            return null;
        }
        for (WeaponComboStep step : attacks.oneHanded) {
            if (step.onPowerAttack != null && step.onPowerAttack.chargeAnimation != null) {
                String animation = step.onPowerAttack.chargeAnimation;
                ResourceLocation location = animation.contains(":")
                        ? ResourceLocation.tryParse(animation)
                        : ResourceLocation.fromNamespaceAndPath(HNS_NAMESPACE, animation);
                return location != null && PlayerAnimResources.hasAnimation(location) ? location : null;
            }
        }
        return null;
    }

    @Nullable
    private static ResourceLocation playerAnimationOf(ResourceLocation moveId) {
        MoveDefinition move = MoveDefinitionLoader.INSTANCE.getMove(moveId);
        if (move == null || move.animation == null) {
            return null;
        }
        ResourceLocation animation = move.animation.contains(":")
                ? ResourceLocation.tryParse(move.animation)
                : ResourceLocation.fromNamespaceAndPath(HNS_NAMESPACE, move.animation);
        return animation != null && PlayerAnimResources.hasAnimation(animation) ? animation : null;
    }

    @Nullable
    private Playback playbackFor(CompanionEntity companion) {
        Playback playback = this.playbacks.get(companion);
        if (playback != null) {
            return playback;
        }
        AbstractClientPlayer viewer = Minecraft.getInstance().player;
        if (viewer == null) {
            return null;
        }
        boolean attacking = ClientMobAnimationManager.getAttackInfo(companion).state.isStarted();
        boolean stancesOn = stancesEnabled();
        boolean holdsStance = stancesOn && !NEUTRAL_POSE.equals(stanceFor(companion, companion.getMainHandItem(), false));
        if (!attacking && !holdsStance) {
            return null;
        }
        playback = new Playback(viewer);
        this.playbacks.put(companion, playback);
        this.updateStance(companion, playback, stancesOn);
        return playback;
    }

    @Nullable
    private Playback activePlayback(CompanionEntity companion) {
        Playback playback = this.playbacks.get(companion);
        return playback != null && playback.stack.isActive() ? playback : null;
    }

    private static float horizontalSpeed(CompanionEntity companion) {
        Vec3 velocity = companion.getDeltaMovement();
        return (float) ((Math.abs(velocity.x) + Math.abs(velocity.z)) / 2.0D);
    }

    @Override
    public boolean isPosing(CompanionEntity companion) {
        return !this.disabled && this.activePlayback(companion) != null;
    }

    @Override
    public int poseStrength(CompanionEntity companion) {
        if (this.disabled) {
            return NOT_POSING;
        }
        Playback playback = this.playbacks.get(companion);
        if (playback == null) {
            return NOT_POSING;
        }
        if (playback.attack.isActive()) {
            return ACTION_POSE;
        }
        return playback.pose.isActive() ? BASE_POSE : NOT_POSING;
    }

    @Override
    public void poseModel(CompanionEntity companion, PlayerModel<CompanionEntity> model) {
        Playback playback = this.activePlayback(companion);
        if (playback == null) {
            return;
        }
        try {
            if (playback.attack.isActive()) {
                this.posePart(playback, model.head, model.hat, "head");
            }
            this.posePart(playback, model.body, model.jacket, "torso");
            this.posePart(playback, model.rightArm, model.rightSleeve, "right_arm");
            this.posePart(playback, model.leftArm, model.leftSleeve, "left_arm");
            if (!playback.drawingBow || playback.attack.isActive()) {
                this.posePart(playback, model.rightLeg, model.rightPants, "right_leg");
                this.posePart(playback, model.leftLeg, model.leftPants, "left_leg");
            }
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    private void posePart(Playback playback, ModelPart part, ModelPart outerLayer, String boneName) {
        PlayerAnimBone bone = RenderUtil.copyVanillaPart(part, playback.bone(boneName));
        bone = playback.stack.get3DTransform(bone);
        RenderUtil.translatePartToBone(part, bone, part.getInitialPose());
        RenderUtil.translatePartToBone(outerLayer, bone, part.getInitialPose());
    }

    @Override
    public void poseWholeBody(CompanionEntity companion, PoseStack poseStack) {
        Playback playback = this.activePlayback(companion);
        if (playback == null) {
            return;
        }
        try {
            PlayerAnimBone body = playback.stack.get3DTransform(new PlayerAnimBone("body"));
            poseStack.scale(body.getScaleX(), body.getScaleY(), body.getScaleZ());
            poseStack.translate(-body.getPosX() / 16.0F, body.getPosY() / 16.0F + 0.75D, body.getPosZ() / 16.0F);
            body.rotX *= -1.0F;
            body.rotY *= -1.0F;
            RenderUtil.rotateMatrixAroundBone(poseStack, body);
            poseStack.translate(0.0D, -0.75D, 0.0D);
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    @Override
    public void translateToHand(CompanionEntity companion, ModelPart arm, PoseStack poseStack) {
        if (this.activePlayback(companion) == null) {
            arm.translateAndRotate(poseStack);
            return;
        }
        poseStack.translate(arm.x / 16.0F, arm.y / 16.0F, arm.z / 16.0F);
        if (arm.xRot != 0.0F || arm.yRot != 0.0F || arm.zRot != 0.0F) {
            RenderUtil.rotateZYX(poseStack.last(), arm.zRot, arm.yRot, arm.xRot);
        }
        poseStack.translate(0.0D, (arm.yScale - 1.0F) * 0.609375D, (arm.zScale - 1.0F) * 0.0625D);
    }

    @Override
    public void offsetHeldItem(CompanionEntity companion, HumanoidArm arm, PoseStack poseStack) {
        Playback playback = this.activePlayback(companion);
        if (playback == null) {
            return;
        }
        try {
            PlayerAnimBone item = playback.bone(itemBoneName(arm));
            item.setToInitialPose();
            playback.stack.get3DTransform(item);
            poseStack.translate(item.getPosX() / 16.0F, -item.getPosY() / 16.0F, item.getPosZ() / 16.0F);
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    @Override
    public void orientHeldItem(CompanionEntity companion, HumanoidArm arm, PoseStack poseStack) {
        Playback playback = this.activePlayback(companion);
        if (playback == null) {
            return;
        }
        PlayerAnimBone item = playback.bone(itemBoneName(arm));
        if (item.getRotY() != 0.0F) {
            poseStack.mulPose(Axis.ZP.rotation(-item.getRotY()));
        }
        if (item.getRotZ() != 0.0F) {
            poseStack.mulPose(Axis.YP.rotation(-item.getRotZ()));
        }
        if (item.getRotX() != 0.0F) {
            poseStack.mulPose(Axis.XP.rotation(-item.getRotX()));
        }
        poseStack.scale(item.getScaleX(), item.getScaleY(), item.getScaleZ());
    }

    private static String itemBoneName(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? "left_item" : "right_item";
    }

    private void disable(Throwable failure) {
        if (this.disabled) {
            return;
        }
        this.disabled = true;
        this.playbacks.clear();
        CompanionPoseAnimators.uninstall(this);
        Dropzone.LOGGER.warn("[dropzone] Hackers 'n Slashers player-animation playback for companions failed and is disabled; "
                + "companions fall back to the mod's own mob animations", failure);
    }
}
