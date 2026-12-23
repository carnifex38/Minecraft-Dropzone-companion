package com.dorosz.dropzone.compat.bettercombat.client;

import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.client.ClientWeaponSwingFallback;
import com.dorosz.dropzone.client.render.CompanionPoseAnimator;
import com.dorosz.dropzone.client.render.CompanionPoseAnimators;
import com.dorosz.dropzone.compat.bettercombat.BetterCombatWeapons;
import com.dorosz.dropzone.compat.bettercombat.SwingTiming;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionWeaponSwingPayload;
import com.dorosz.dropzone.network.CompanionWeaponSwingSink;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.AnimationStack;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.api.layered.modifier.MirrorModifier;
import dev.kosmx.playerAnim.api.layered.modifier.SpeedModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.impl.animation.AnimationApplier;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class BetterCombatPoseAnimator implements CompanionPoseAnimator {
    private static final int STANCE_LAYER_PRIORITY = 100;
    private static final int SWING_LAYER_PRIORITY = 1000;
    private static final int SWING_FADE_TICKS = 2;
    private static final int STANCE_FADE_TICKS = 5;
    private static final float WALKING_LIMB_SPEED = 0.15F;
    private static final float BODY_PIVOT_HEIGHT = 0.7F;
    private static final float MODEL_UNITS_PER_BLOCK = 16.0F;

    private static final class Playback {
        final AnimationStack stack = new AnimationStack();
        final MirrorModifier stanceMirror = new MirrorModifier(false);
        final MirrorModifier swingMirror = new MirrorModifier(false);
        final SpeedModifier swingSpeed = new SpeedModifier(1.0F);
        final ModifierLayer<IAnimation> stance = new ModifierLayer<>(null, this.stanceMirror);
        final ModifierLayer<IAnimation> swing = new ModifierLayer<>(null, this.swingSpeed, this.swingMirror);
        final AnimationApplier applier;
        String stanceId = "";
        int windUpTicksLeft;
        float followThroughSpeed = 1.0F;

        Playback() {
            this.stack.addAnimLayer(STANCE_LAYER_PRIORITY, this.stance);
            this.stack.addAnimLayer(SWING_LAYER_PRIORITY, this.swing);
            this.applier = new AnimationApplier(this.stack);
        }
    }

    private final Map<CompanionEntity, Playback> playbacks = new WeakHashMap<>();
    private volatile boolean disabled;

    private BetterCombatPoseAnimator() {
    }

    public static BetterCombatPoseAnimator create() {
        Objects.requireNonNull(PlayerAnimationRegistry.getAnimations());
        Objects.requireNonNull(Ease.INOUTSINE);
        requireWithoutInitializing("net.bettercombat.logic.WeaponRegistry");
        requireWithoutInitializing("net.bettercombat.api.WeaponAttributes");
        BetterCombatPoseAnimator animator = new BetterCombatPoseAnimator();
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, animator::onClientTick);
        CompanionWeaponSwingSink.install(animator::onSwingAnnounced);
        return animator;
    }

    private static void requireWithoutInitializing(String className) {
        try {
            Class.forName(className, false, BetterCombatPoseAnimator.class.getClassLoader());
        } catch (ClassNotFoundException missing) {
            throw new IllegalStateException("Better Combat no longer has " + className, missing);
        }
    }

    private void onSwingAnnounced(CompanionWeaponSwingPayload payload) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        Entity entity = Minecraft.getInstance().level.getEntity(payload.entityId());
        if (!(entity instanceof CompanionEntity companion)) {
            return;
        }
        if (this.disabled) {
            ClientWeaponSwingFallback.swingTheVanillaWay(companion);
            return;
        }
        try {
            Optional<KeyframeAnimation> animation = animationNamed(payload.animationId());
            if (animation.isEmpty()) {
                ClientWeaponSwingFallback.swingTheVanillaWay(companion);
                return;
            }
            this.startSwing(companion, animation.get(), payload);
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            ClientWeaponSwingFallback.swingTheVanillaWay(companion);
        }
    }

    private void startSwing(CompanionEntity companion, KeyframeAnimation animation, CompanionWeaponSwingPayload payload) {
        Playback playback = this.playbacks.computeIfAbsent(companion, ignored -> new Playback());
        int animationTicks = Math.max(1, animation.endTick);
        playback.swingSpeed.speed = SwingTiming.windUpPlaybackSpeed(animationTicks, payload.windUpShare(), payload.windUpTicks(), payload.swingTicks());
        playback.followThroughSpeed = SwingTiming.followThroughPlaybackSpeed(animationTicks, payload.windUpShare(), payload.windUpTicks(), payload.swingTicks());
        playback.windUpTicksLeft = Math.max(1, payload.windUpTicks());
        playback.swingMirror.setEnabled(swingsWithTheLeftArm(companion));
        playback.swing.replaceAnimationWithFade(fade(SWING_FADE_TICKS), new KeyframeAnimationPlayer(animation), true);
    }

    private static boolean swingsWithTheLeftArm(CompanionEntity companion) {
        return companion.getMainArm() == HumanoidArm.LEFT;
    }

    private static AbstractFadeModifier fade(int ticks) {
        return AbstractFadeModifier.standardFadeIn(ticks, Ease.INOUTSINE);
    }

    private static Optional<KeyframeAnimation> animationNamed(String animationId) {
        ResourceLocation id = animationId == null || animationId.isBlank() ? null : ResourceLocation.tryParse(animationId);
        if (id == null) {
            return Optional.empty();
        }
        return PlayerAnimationRegistry.getAnimationOptional(id)
                .filter(KeyframeAnimation.class::isInstance)
                .map(KeyframeAnimation.class::cast);
    }

    private void onClientTick(ClientTickEvent.Post event) {
        if (this.disabled || Minecraft.getInstance().isPaused()) {
            return;
        }
        try {
            Iterator<Map.Entry<CompanionEntity, Playback>> entries = this.playbacks.entrySet().iterator();
            while (entries.hasNext()) {
                Map.Entry<CompanionEntity, Playback> entry = entries.next();
                CompanionEntity companion = entry.getKey();
                Playback playback = entry.getValue();
                if (companion == null || companion.isRemoved()) {
                    entries.remove();
                    continue;
                }
                this.followTheSwing(playback);
                this.followTheStance(companion, playback);
                playback.stack.tick();
                if (!playback.stack.isActive() && playback.stanceId.isEmpty()) {
                    entries.remove();
                }
            }
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    private void followTheSwing(Playback playback) {
        if (playback.windUpTicksLeft <= 0) {
            return;
        }
        playback.windUpTicksLeft--;
        if (playback.windUpTicksLeft == 0) {
            playback.swingSpeed.speed = playback.followThroughSpeed;
        }
    }

    private void followTheStance(CompanionEntity companion, Playback playback) {
        String wanted = stanceWantedBy(companion);
        if (wanted.equals(playback.stanceId)) {
            return;
        }
        playback.stanceId = wanted;
        playback.stanceMirror.setEnabled(swingsWithTheLeftArm(companion));
        IAnimation pose = animationNamed(wanted).map(KeyframeAnimationPlayer::new).orElse(null);
        if (pose == null && playback.stance.getAnimation() == null) {
            return;
        }
        playback.stance.replaceAnimationWithFade(fade(STANCE_FADE_TICKS), pose, true);
    }

    private static String stanceWantedBy(CompanionEntity companion) {
        if (!canHoldAStance(companion)) {
            return "";
        }
        return BetterCombatWeapons.stanceOf(BetterCombatWeapons.attributesOf(companion.getMainHandItem()));
    }

    private static boolean canHoldAStance(CompanionEntity companion) {
        return companion.isAlive()
                && !companion.isDeadOrDying()
                && !companion.isSleeping()
                && companion.getPose() == Pose.STANDING
                && !companion.isPassenger()
                && !companion.isInSittingPose()
                && !companion.isUsingItem()
                && !companion.swinging;
    }

    @Override
    public void beginFrame(CompanionEntity companion, float partialTick) {
        if (this.disabled) {
            return;
        }
        try {
            Playback playback = this.playbacks.get(companion);
            if (playback == null) {
                if (stanceWantedBy(companion).isEmpty()) {
                    return;
                }
                playback = new Playback();
                this.playbacks.put(companion, playback);
                this.followTheStance(companion, playback);
            }
            playback.stack.setupAnim(partialTick);
            playback.applier.setTickDelta(partialTick);
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    @Override
    public boolean isPosing(CompanionEntity companion) {
        if (this.disabled) {
            return false;
        }
        Playback playback = this.playbacks.get(companion);
        return playback != null && playback.stack.isActive();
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
        if (playback.swing.isActive()) {
            return ACTION_POSE;
        }
        return playback.stance.isActive() ? BASE_POSE : NOT_POSING;
    }

    @Override
    public void poseModel(CompanionEntity companion, PlayerModel<CompanionEntity> model) {
        Playback playback = this.disabled ? null : this.playbacks.get(companion);
        if (playback == null) {
            return;
        }
        try {
            float lookPitch = model.head.xRot;
            playback.applier.updatePart("head", model.head);
            model.head.xRot = lookPitch;
            playback.applier.updatePart("torso", model.body);
            playback.applier.updatePart("rightArm", model.rightArm);
            playback.applier.updatePart("leftArm", model.leftArm);
            if (companion.walkAnimation.speed() <= WALKING_LIMB_SPEED) {
                playback.applier.updatePart("rightLeg", model.rightLeg);
                playback.applier.updatePart("leftLeg", model.leftLeg);
            }
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    @Override
    public void poseWholeBody(CompanionEntity companion, PoseStack poseStack) {
        Playback playback = this.disabled ? null : this.playbacks.get(companion);
        if (playback == null) {
            return;
        }
        try {
            Vec3f scale = playback.applier.get3DTransform("body", TransformType.SCALE, new Vec3f(1.0F, 1.0F, 1.0F));
            Vec3f position = playback.applier.get3DTransform("body", TransformType.POSITION, Vec3f.ZERO);
            Vec3f rotation = playback.applier.get3DTransform("body", TransformType.ROTATION, Vec3f.ZERO);
            poseStack.scale(scale.getX(), scale.getY(), scale.getZ());
            poseStack.translate(position.getX(), position.getY() + BODY_PIVOT_HEIGHT, position.getZ());
            turn(poseStack, rotation);
            poseStack.translate(0.0F, -BODY_PIVOT_HEIGHT, 0.0F);
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    @Override
    public void orientHeldItem(CompanionEntity companion, HumanoidArm arm, PoseStack poseStack) {
        Playback playback = this.disabled ? null : this.playbacks.get(companion);
        if (playback == null) {
            return;
        }
        try {
            String item = arm == HumanoidArm.LEFT ? "leftItem" : "rightItem";
            Vec3f scale = playback.applier.get3DTransform(item, TransformType.SCALE, new Vec3f(1.0F, 1.0F, 1.0F));
            Vec3f position = playback.applier.get3DTransform(item, TransformType.POSITION, Vec3f.ZERO);
            Vec3f rotation = playback.applier.get3DTransform(item, TransformType.ROTATION, Vec3f.ZERO);
            poseStack.scale(scale.getX(), scale.getY(), scale.getZ());
            poseStack.translate(
                    position.getX() / MODEL_UNITS_PER_BLOCK, position.getY() / MODEL_UNITS_PER_BLOCK, position.getZ() / MODEL_UNITS_PER_BLOCK);
            turn(poseStack, rotation);
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    private static void turn(PoseStack poseStack, Vec3f rotation) {
        poseStack.mulPose(Axis.ZP.rotation(rotation.getZ()));
        poseStack.mulPose(Axis.YP.rotation(rotation.getY()));
        poseStack.mulPose(Axis.XP.rotation(rotation.getX()));
    }

    private void disable(Throwable failure) {
        if (this.disabled) {
            return;
        }
        this.disabled = true;
        this.playbacks.clear();
        CompanionPoseAnimators.uninstall(this);
        CompanionWeaponSwingSink.install(ClientWeaponSwingFallback::handle);
        Dropzone.LOGGER.warn("[dropzone] Better Combat attack animations and weapon stances for companions failed and are disabled; "
                + "companions keep swinging the vanilla way", failure);
    }
}
