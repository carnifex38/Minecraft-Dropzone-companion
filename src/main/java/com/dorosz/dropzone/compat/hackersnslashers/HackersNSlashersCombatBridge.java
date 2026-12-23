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
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.enums.WeaponStyle;
import net.dndats.hackersandslashers.datapacks.models.MobModifiersOverride;
import net.dndats.hackersandslashers.datapacks.models.MovesetActionData;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;

public final class HackersNSlashersCombatBridge implements CombatIntegration {

    public static final int PARRY_STAGGER_TICKS = 30;
    public static final float RIPOSTE_DAMAGE_MULTIPLIER = 1.5F;
    public static final String JUMP_ATTACK_MOVESET_KEY = "dropzone:jump_attack";
    public static final String STYLE_MOVESET_KEY_PREFIX = "dropzone:style/";
    public static final String JUMP_ATTACK_EVENT = "hackersandslashers:hns_weapon_jump_attack_event";
    public static final String ATTACK_EVENT = "hackersandslashers:hns_weapon_attack_event";
    public static final int JUMP_ATTACK_COOLDOWN_TICKS = 200;
    public static final int POWER_ATTACK_COOLDOWN_TICKS = 120;
    public static final double POWER_ATTACK_MIN_DISTANCE = 2.2D;
    public static final int COMBO_RESET_TICKS = 80;
    private static final float DEFAULT_ATTACK_RANGE = 2.5F;

    private static final class SwingMemory {
        long lastSwingGameTime = Long.MIN_VALUE / 4;
        long lastJumpGameTime = Long.MIN_VALUE / 4;
        long lastPowerGameTime = Long.MIN_VALUE / 4;
        int lastTargetId = -1;
        int nextComboIndex;
        int swingCount;
        String lastMoveId = "";
    }

    private static final class ReachMemory {
        Item item;
        MobModifiersOverride override;
        double reach;
    }

    private final Map<Mob, SwingMemory> swingMemories = new WeakHashMap<>();
    private final Map<Mob, ReachMemory> reachMemories = new WeakHashMap<>();
    private volatile boolean disabled;

    void probe() {
        Objects.requireNonNull(ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT);
        Objects.requireNonNull(ModMobEffects.STAGGER);
        Objects.requireNonNull(ModSounds.PLAYER_PARRY);
        Objects.requireNonNull(MobBehaviorOverrideLoader.INSTANCE);
        Objects.requireNonNull(MoveDefinitionLoader.INSTANCE);
        ServerMobCombatManager.isExecutingDelayed();
    }

    @Override
    public boolean isPresent() {
        return !this.disabled;
    }

    @Override
    public boolean guardsWithShield() {
        return !this.disabled;
    }

    @Override
    public boolean writesHitDamageIntoBaseAttackDamage() {
        return true;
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
            List<WeaponComboStep> combo = movesetFor(attacker, override);
            if (combo.isEmpty() || !everyTrackingPlayerHasChannel(attacker, S2C_PacketPlayMobAnimation.TYPE)) {
                return AttackStart.NOT_HANDLED;
            }
            SwingMemory memory = this.swingMemories.computeIfAbsent(attacker, mob -> new SwingMemory());
            long now = attacker.level().getGameTime();
            boolean comboExpired = now - memory.lastSwingGameTime > COMBO_RESET_TICKS;
            boolean newTarget = target.getId() != memory.lastTargetId;
            if (comboExpired) {
                memory.nextComboIndex = 0;
            }
            WeaponComboStep step = comboExpired || newTarget ? this.openerIfReady(attacker, target, override, combo, memory, now) : null;
            if (step == null) {
                int index = memory.nextComboIndex % combo.size();
                step = combo.get(index);
                memory.nextComboIndex = (index + 1) % combo.size();
            }
            if (!MoveDefinitionLoader.INSTANCE.hasMove(ResourceLocation.parse(step.moveId))) {
                return AttackStart.NOT_HANDLED;
            }
            float attackRange = (float) reachOf(combo, override);
            ServerMobCombatManager.scheduleAttack(attacker, target, step, attackRange);
            memory.lastSwingGameTime = now;
            memory.lastTargetId = target.getId();
            memory.lastMoveId = step.moveId;
            memory.swingCount++;
            return AttackStart.SCHEDULED;
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return AttackStart.NOT_HANDLED;
        }
    }

    private WeaponComboStep openerIfReady(Mob attacker, Entity target, MobModifiersOverride override, List<WeaponComboStep> combo, SwingMemory memory, long now) {
        if (!attacker.onGround()) {
            return null;
        }
        WeaponComboStep jump = singleStep(override, JUMP_ATTACK_MOVESET_KEY);
        if (jump != null && now - memory.lastJumpGameTime >= JUMP_ATTACK_COOLDOWN_TICKS && jumpAttackAllowed(attacker.getMainHandItem())) {
            memory.lastJumpGameTime = now;
            return jump;
        }
        WeaponComboStep power = powerAttackOf(combo);
        if (power != null
                && now - memory.lastPowerGameTime >= POWER_ATTACK_COOLDOWN_TICKS
                && attacker.distanceTo(target) >= POWER_ATTACK_MIN_DISTANCE) {
            memory.lastPowerGameTime = now;
            return power;
        }
        return null;
    }

    private static double reachOf(List<WeaponComboStep> combo, MobModifiersOverride override) {
        if (!combo.isEmpty() && combo.get(0).mobAttackRange != null) {
            return combo.get(0).mobAttackRange;
        }
        return override.combat.attackRange != null ? override.combat.attackRange : DEFAULT_ATTACK_RANGE;
    }

    @Override
    public double meleeReach(Mob attacker) {
        if (!this.animatedAttacksAvailable()) {
            return 0.0D;
        }
        try {
            MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType()));
            if (override == null || override.combat == null) {
                return 0.0D;
            }
            Item item = attacker.getMainHandItem().getItem();
            ReachMemory memory = this.reachMemories.computeIfAbsent(attacker, mob -> new ReachMemory());
            if (memory.item != item || memory.override != override) {
                memory.item = item;
                memory.override = override;
                memory.reach = reachOf(movesetFor(attacker, override), override);
            }
            return memory.reach;
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return 0.0D;
        }
    }

    public static WeaponStyle styleOf(ItemStack weapon) {
        WeaponStatOverride preset = ItemHelper.resolvePresetStats(weapon);
        return preset != null && preset.weaponStyle != null ? preset.weaponStyle : WeaponStyle.identify(weapon);
    }

    public static String styleMovesetKey(WeaponStyle style) {
        return STYLE_MOVESET_KEY_PREFIX + style.getPresetJsonName();
    }

    static boolean jumpAttackAllowed(ItemStack weapon) {
        if (weapon.isEmpty()) {
            return true;
        }
        WeaponStatOverride preset = ItemHelper.resolvePresetStats(weapon);
        if (preset == null || preset.moveset == null) {
            return true;
        }
        MovesetActionData jump = preset.moveset.actions.get(JUMP_ATTACK_EVENT);
        return jump != null && !jump.oneHanded.isEmpty();
    }

    private static List<WeaponComboStep> movesetFor(Mob attacker, MobModifiersOverride override) {
        ItemStack weapon = attacker.getMainHandItem();
        if (!weapon.isEmpty()) {
            Map<String, List<WeaponComboStep>> entries = override.combat.overrides;
            List<WeaponComboStep> byItem = entries.get(BuiltInRegistries.ITEM.getKey(weapon.getItem()).toString());
            if (byItem != null && !byItem.isEmpty()) {
                return byItem;
            }
            for (TagKey<Item> tag : weapon.getTags().toList()) {
                List<WeaponComboStep> byTag = entries.get("#" + tag.location());
                if (byTag != null && !byTag.isEmpty()) {
                    return byTag;
                }
            }
            List<WeaponComboStep> byStyle = entries.get(styleMovesetKey(styleOf(weapon)));
            if (byStyle != null && !byStyle.isEmpty()) {
                return byStyle;
            }
        }
        return DatapackHelper.getMobMoveset(attacker);
    }

    private static WeaponComboStep powerAttackOf(List<WeaponComboStep> combo) {
        for (WeaponComboStep step : combo) {
            if (step.onPowerAttack != null && step.onPowerAttack.moveId != null) {
                return step.onPowerAttack;
            }
        }
        return null;
    }

    private static WeaponComboStep singleStep(MobModifiersOverride override, String movesetKey) {
        List<WeaponComboStep> steps = override.combat.overrides.get(movesetKey);
        return steps == null || steps.isEmpty() ? null : steps.get(0);
    }

    @Override
    public int animatedSwingCount(Mob attacker) {
        SwingMemory memory = this.swingMemories.get(attacker);
        return memory == null ? 0 : memory.swingCount;
    }

    @Override
    public String describeLastAnimatedAttack(Mob attacker) {
        SwingMemory memory = this.swingMemories.get(attacker);
        return memory == null ? "" : memory.lastMoveId;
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
    public boolean suspendsAiForSwing(Mob attacker) {
        if (this.disabled) {
            return false;
        }
        try {
            return ServerMobCombatManager.isBusy(attacker) && !attacker.hasEffect(ModMobEffects.STAGGER);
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
