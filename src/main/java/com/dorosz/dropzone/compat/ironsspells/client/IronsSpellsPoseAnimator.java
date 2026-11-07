package com.dorosz.dropzone.compat.ironsspells.client;

import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.client.render.CompanionPoseAnimator;
import com.dorosz.dropzone.client.render.CompanionPoseAnimators;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionSpellAnimationPayload;
import com.dorosz.dropzone.network.CompanionSpellAnimationSink;

import dev.kosmx.playerAnim.api.layered.AnimationStack;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.impl.animation.AnimationApplier;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class IronsSpellsPoseAnimator implements CompanionPoseAnimator {
    private static final int LAYER_PRIORITY = 1000;
    private static final int START_FADE_TICKS = 2;
    private static final int CANCEL_FADE_TICKS = 4;

    private static final class Playback {
        final AnimationStack stack = new AnimationStack();
        final ModifierLayer<IAnimation> layer = new ModifierLayer<>();
        final AnimationApplier applier;

        Playback() {
            this.stack.addAnimLayer(LAYER_PRIORITY, this.layer);
            this.applier = new AnimationApplier(this.stack);
        }
    }

    private final Map<CompanionEntity, Playback> playbacks = new WeakHashMap<>();
    private volatile boolean disabled;

    private IronsSpellsPoseAnimator() {
    }

    public static IronsSpellsPoseAnimator create() {
        Objects.requireNonNull(PlayerAnimationRegistry.getAnimations());
        Objects.requireNonNull(SpellRegistry.none());
        Objects.requireNonNull(Ease.INOUTSINE);
        IronsSpellsPoseAnimator animator = new IronsSpellsPoseAnimator();
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, animator::onClientTick);
        CompanionSpellAnimationSink.install(animator::onAnnouncement);
        return animator;
    }

    private void onAnnouncement(CompanionSpellAnimationPayload payload) {
        if (this.disabled || Minecraft.getInstance().level == null) {
            return;
        }
        Entity entity = Minecraft.getInstance().level.getEntity(payload.entityId());
        if (!(entity instanceof CompanionEntity companion)) {
            return;
        }
        try {
            switch (payload.phase()) {
                case START -> this.start(companion, payload.spellId());
                case FINISH -> this.finish(companion, payload.spellId(), false);
                case CANCEL -> this.finish(companion, payload.spellId(), true);
            }
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    private void start(CompanionEntity companion, String spellId) {
        Optional<KeyframeAnimation> animation = animationOf(SpellRegistry.getSpell(spellId).getCastStartAnimation());
        if (animation.isEmpty()) {
            return;
        }
        this.playbackOf(companion).layer.replaceAnimationWithFade(fade(START_FADE_TICKS), new KeyframeAnimationPlayer(animation.get()), true);
    }

    private void finish(CompanionEntity companion, String spellId, boolean cancelled) {
        AnimationHolder finishing = SpellRegistry.getSpell(spellId).getCastFinishAnimation();
        Optional<KeyframeAnimation> animation = cancelled ? Optional.empty() : animationOf(finishing);
        if (animation.isPresent()) {
            this.playbackOf(companion).layer.replaceAnimationWithFade(fade(START_FADE_TICKS), new KeyframeAnimationPlayer(animation.get()), true);
            return;
        }
        Playback playback = this.playbacks.get(companion);
        if (playback != null && (!finishing.isPass || holdsIndefinitely(playback))) {
            playback.layer.replaceAnimationWithFade(fade(CANCEL_FADE_TICKS), null, false);
        }
    }

    private Playback playbackOf(CompanionEntity companion) {
        return this.playbacks.computeIfAbsent(companion, ignored -> new Playback());
    }

    private static boolean holdsIndefinitely(Playback playback) {
        return playback.layer.getAnimation() instanceof KeyframeAnimationPlayer player && player.isInfinite();
    }

    private static AbstractFadeModifier fade(int ticks) {
        return AbstractFadeModifier.standardFadeIn(ticks, Ease.INOUTSINE);
    }

    private static Optional<KeyframeAnimation> animationOf(AnimationHolder holder) {
        if (holder.isPass) {
            return Optional.empty();
        }
        return holder.getForPlayer()
                .flatMap(PlayerAnimationRegistry::getAnimationOptional)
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
                if (companion == null || companion.isRemoved()) {
                    entries.remove();
                    continue;
                }
                entry.getValue().stack.tick();
                if (!entry.getValue().stack.isActive()) {
                    entries.remove();
                }
            }
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    @Override
    public void beginFrame(CompanionEntity companion, float partialTick) {
        Playback playback = this.disabled ? null : this.playbacks.get(companion);
        if (playback == null) {
            return;
        }
        try {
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
    public void poseModel(CompanionEntity companion, PlayerModel<CompanionEntity> model) {
        Playback playback = this.disabled ? null : this.playbacks.get(companion);
        if (playback == null) {
            return;
        }
        try {
            playback.applier.updatePart("head", model.head);
            playback.applier.updatePart("torso", model.body);
            playback.applier.updatePart("rightArm", model.rightArm);
            playback.applier.updatePart("leftArm", model.leftArm);
            playback.applier.updatePart("rightLeg", model.rightLeg);
            playback.applier.updatePart("leftLeg", model.leftLeg);
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    private void disable(Throwable failure) {
        if (this.disabled) {
            return;
        }
        this.disabled = true;
        this.playbacks.clear();
        CompanionPoseAnimators.uninstall(this);
        CompanionSpellAnimationSink.install(payload -> {});
        Dropzone.LOGGER.warn("[dropzone] Iron's Spells 'n Spellbooks cast animations for companions failed and are disabled; "
                + "companions keep casting without them", failure);
    }
}
