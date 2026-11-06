package com.dorosz.dropzone.compat.hackersnslashers;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.compat.CombatIntegration;
import com.dorosz.dropzone.entity.CompanionCombat;

import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayMobAnimation;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnParryVFX;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnStaggerParticle;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.datapacks.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.datapacks.models.MobModifiersOverride;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;

public final class HackersNSlashersCombatBridge implements CombatIntegration {

    public static final int PARRY_STAGGER_TICKS = 30;
    public static final float RIPOSTE_DAMAGE_MULTIPLIER = 1.5F;
    public static final String JUMP_ATTACK_MOVESET_KEY = "dropzone:jump_attack";
    public static final int JUMP_ATTACK_COOLDOWN_TICKS = 200;
    private static final float DEFAULT_ATTACK_RANGE = 2.5F;

    private final Map<Mob, Long> lastJumpAttackGameTime = new WeakHashMap<>();
    private volatile boolean disabled;

    void probe() {
        Objects.requireNonNull(ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT);
        Objects.requireNonNull(ModMobEffects.STAGGER);
        Objects.requireNonNull(ModSounds.PLAYER_PARRY);
        Objects.requireNonNull(MobBehaviorOverrideLoader.INSTANCE);
        ServerMobCombatManager.isExecutingDelayed();
    }

    @Override
    public boolean animatedAttacksAvailable() {
        return !this.disabled && ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT.get();
    }

    @Override
    public AttackStart beginAnimatedAttack(Mob attacker, Entity target) {
        if (!this.animatedAttacksAvailable()) {
            return AttackStart.NOT_HANDLED;
        }
        try {
            if (ServerMobCombatManager.isExecutingDelayed()) {
                return AttackStart.NOT_HANDLED;
            }
            if (ServerMobCombatManager.isBusy(attacker)) {
                return AttackStart.BUSY;
            }
            MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType()));
            if (override == null || override.combat == null) {
                return AttackStart.NOT_HANDLED;
            }
            List<WeaponComboStep> moveset = DatapackHelper.getMobMoveset(attacker);
            if (moveset.isEmpty() || !everyTrackingPlayerHasChannel(attacker, S2C_PacketPlayMobAnimation.TYPE)) {
                return AttackStart.NOT_HANDLED;
            }
            float attackRange = override.combat.attackRange != null ? override.combat.attackRange : DEFAULT_ATTACK_RANGE;
            WeaponComboStep jumpAttack = this.jumpAttackIfReady(attacker, override);
            if (jumpAttack != null) {
                this.lastJumpAttackGameTime.put(attacker, attacker.level().getGameTime());
                ServerMobCombatManager.scheduleAttack(attacker, target, jumpAttack, attackRange);
                return AttackStart.SCHEDULED;
            }
            WeaponComboStep step = moveset.get(ServerMobCombatManager.getAndIncrementComboStep(attacker, moveset.size()));
            ServerMobCombatManager.scheduleAttack(attacker, target, step, attackRange);
            return AttackStart.SCHEDULED;
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return AttackStart.NOT_HANDLED;
        }
    }

    private WeaponComboStep jumpAttackIfReady(Mob attacker, MobModifiersOverride override) {
        List<WeaponComboStep> jumpAttacks = override.combat.overrides.get(JUMP_ATTACK_MOVESET_KEY);
        if (jumpAttacks == null || jumpAttacks.isEmpty() || !attacker.onGround()) {
            return null;
        }
        long now = attacker.level().getGameTime();
        Long lastUse = this.lastJumpAttackGameTime.get(attacker);
        if (lastUse != null && now - lastUse < JUMP_ATTACK_COOLDOWN_TICKS) {
            return null;
        }
        return jumpAttacks.get(0);
    }

    @Override
    public boolean isDeliveringAnimatedHit() {
        if (this.disabled) {
            return false;
        }
        try {
            return ServerMobCombatManager.isExecutingDelayed();
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return false;
        }
    }

    @Override
    public boolean isWindingUp(Mob attacker) {
        if (this.disabled) {
            return false;
        }
        try {
            return ServerMobCombatManager.isBusy(attacker);
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return false;
        }
    }

    @Override
    public float damageMultiplierAgainst(LivingEntity target) {
        if (this.disabled) {
            return 1.0F;
        }
        try {
            return target.hasEffect(ModMobEffects.STAGGER) ? RIPOSTE_DAMAGE_MULTIPLIER : 1.0F;
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return 1.0F;
        }
    }

    @Override
    public void onParry(Mob defender, LivingEntity attacker) {
        if (this.disabled) {
            return;
        }
        try {
            attacker.addEffect(new MobEffectInstance(ModMobEffects.STAGGER, PARRY_STAGGER_TICKS, 0, false, false));
            sendToTrackingPlayersWithChannel(attacker, new S2C_PacketSpawnStaggerParticle(attacker.getId(), PARRY_STAGGER_TICKS));
            if (attacker instanceof Mob staggeredMob) {
                MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(BuiltInRegistries.ENTITY_TYPE.getKey(staggeredMob.getType()));
                if (override != null && override.stances.containsKey("onStaggered")) {
                    ResourceLocation staggerAnimation = ResourceLocation.parse(override.stances.get("onStaggered"));
                    sendToTrackingPlayersWithChannel(staggeredMob, new S2C_PacketPlayMobAnimation(staggeredMob.getId(), staggerAnimation, 1.0F));
                }
            }
            sendToTrackingPlayersWithChannel(defender, new S2C_PacketSpawnParryVFX(defender.getId(), attacker.getId()));
            defender.level().playSound(
                    null, defender.blockPosition(), ModSounds.PLAYER_PARRY.get(), SoundSource.NEUTRAL,
                    0.75F, 0.9F + defender.getRandom().nextFloat() * 0.2F
            );
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
        }
    }

    public boolean isDisabled() {
        return this.disabled;
    }

    private static boolean everyTrackingPlayerHasChannel(Entity entity, CustomPacketPayload.Type<?> type) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        for (ServerPlayer player : serverLevel.getChunkSource().chunkMap.getPlayers(new ChunkPos(entity.blockPosition()), false)) {
            if (!player.connection.hasChannel(type)) {
                return false;
            }
        }
        return true;
    }

    private static void sendToTrackingPlayersWithChannel(Entity entity, CustomPacketPayload payload) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        for (ServerPlayer player : serverLevel.getChunkSource().chunkMap.getPlayers(new ChunkPos(entity.blockPosition()), false)) {
            if (player.connection.hasChannel(payload.type())) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    private void disable(Throwable failure) {
        if (this.disabled) {
            return;
        }
        this.disabled = true;
        CompanionCombat.uninstall(this);
        Dropzone.LOGGER.warn("[dropzone] Hackers 'n Slashers combat bridge failed and is disabled; companions fall back to vanilla attacks and blocking", failure);
    }
}
