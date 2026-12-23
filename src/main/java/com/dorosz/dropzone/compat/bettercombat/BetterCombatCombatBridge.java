package com.dorosz.dropzone.compat.bettercombat;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.BodyParts;
import com.dorosz.dropzone.ai.combat.WideSwingTargets;
import com.dorosz.dropzone.compat.CombatIntegration;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionWeaponSwings;

import net.bettercombat.BetterCombatMod;
import net.bettercombat.api.WeaponAttributes;
import net.bettercombat.config.ServerConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class BetterCombatCombatBridge implements CombatIntegration {
    public static final double AIMED_TARGET_GRACE = 0.5D;
    private static final double DEFAULT_ATTACKS_PER_SECOND = 4.0D;
    private static final long WEAPON_MEMORY_TICKS = 100L;

    private static final class Combo {
        long lastSwingGameTime = Long.MIN_VALUE / 4;
        int swingsInThisCombo;
        int swingCount;
        String lastAnimationId = "";
    }

    private static final class WeaponMemory {
        ItemStack stack = ItemStack.EMPTY;
        long readAtGameTime = Long.MIN_VALUE / 4;
        WeaponAttributes attributes;
    }

    private record PendingSwing(CompanionEntity attacker, int aimedTargetId, WeaponAttributes.Attack attack, double reach, long dueGameTime) {}

    private record Delivery(Mob attacker, float damageMultiplier) {}

    private final Map<Mob, Combo> combos = new WeakHashMap<>();
    private final Map<Mob, WeaponMemory> weaponMemories = new WeakHashMap<>();
    private final Map<Mob, PendingSwing> pendingSwings = new LinkedHashMap<>();
    private Delivery delivering;
    private volatile boolean disabled;
    private boolean listening;

    void listenToServerTicks() {
        if (this.listening) {
            return;
        }
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, this::onServerTick);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, this::onServerStopped);
        this.listening = true;
    }

    public boolean isListeningToServerTicks() {
        return this.listening;
    }

    public boolean isDisabled() {
        return this.disabled;
    }

    @Override
    public boolean isPresent() {
        return !this.disabled;
    }

    @Override
    public boolean animatedAttacksAvailable() {
        return !this.disabled;
    }

    @Override
    public boolean restartsAttackPaceOnDeliveredHits() {
        return false;
    }

    @Override
    public boolean hitsEveryTargetOfItsSwings() {
        return true;
    }

    @Override
    public AttackStart beginAnimatedAttack(Mob attacker, Entity target) {
        if (this.disabled || this.delivering != null || !(attacker instanceof CompanionEntity companion)) {
            return AttackStart.NOT_HANDLED;
        }
        if (this.pendingSwings.containsKey(attacker)) {
            return AttackStart.BUSY;
        }
        try {
            ServerConfig settings = BetterCombatMod.config;
            WeaponAttributes attributes = BetterCombatWeapons.attributesOf(attacker.getMainHandItem());
            List<WeaponAttributes.Attack> attacks = BetterCombatWeapons.attacksUsableBy(attacker, attributes);
            if (settings == null || attacks.isEmpty()) {
                return AttackStart.NOT_HANDLED;
            }
            long now = attacker.level().getGameTime();
            float swingTicks = SwingTiming.swingTicks(attacksPerSecondOf(attacker));
            Combo combo = this.combos.computeIfAbsent(attacker, mob -> new Combo());
            if (now - combo.lastSwingGameTime > SwingTiming.comboMemoryTicks(swingTicks, settings.combo_reset_rate)) {
                combo.swingsInThisCombo = 0;
            }
            WeaponAttributes.Attack attack = attacks.get(SwingTiming.comboStep(combo.swingsInThisCombo, attacks.size()));
            int windUpTicks = SwingTiming.windUpTicks(swingTicks, attack.upswing(), Math.max(0.0F, Math.min(1.0F, settings.upswing_multiplier)));
            double reach = BetterCombatWeapons.reachOf(attacker, attributes) * Math.max(0.0F, attack.rangeMultiplier());
            this.pendingSwings.put(attacker, new PendingSwing(companion, target.getId(), attack, reach, now + windUpTicks));
            combo.lastSwingGameTime = now;
            combo.swingsInThisCombo++;
            combo.swingCount++;
            combo.lastAnimationId = attack.animation() == null ? "" : attack.animation();
            CompanionWeaponSwings.announce(attacker, combo.lastAnimationId, windUpTicks, swingTicks, (float) attack.upswing());
            return AttackStart.SCHEDULED;
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return AttackStart.NOT_HANDLED;
        }
    }

    private void onServerTick(ServerTickEvent.Post event) {
        if (this.disabled || this.pendingSwings.isEmpty()) {
            return;
        }
        List<PendingSwing> due = new ArrayList<>();
        Iterator<PendingSwing> swings = this.pendingSwings.values().iterator();
        while (swings.hasNext()) {
            PendingSwing swing = swings.next();
            CompanionEntity attacker = swing.attacker();
            if (attacker.isRemoved() || !attacker.isAlive()) {
                swings.remove();
            } else if (attacker.level().getGameTime() >= swing.dueGameTime()) {
                swings.remove();
                due.add(swing);
            }
        }
        for (PendingSwing swing : due) {
            try {
                this.deliver(swing);
            } catch (RuntimeException | LinkageError failure) {
                this.disable(failure);
                return;
            }
        }
    }

    private void onServerStopped(ServerStoppedEvent event) {
        this.pendingSwings.clear();
        this.delivering = null;
    }

    private void deliver(PendingSwing swing) {
        CompanionEntity attacker = swing.attacker();
        if (!(attacker.level() instanceof ServerLevel level)) {
            return;
        }
        playSwingSound(level, attacker, swing.attack().swingSound());
        List<Entity> struck = this.targetsOf(level, swing);
        if (struck.isEmpty()) {
            return;
        }
        float damageMultiplier = (float) swing.attack().damageMultiplier() * crowdedSwingShare(attacker, struck.size());
        boolean hitsLandDuringTheHurtCooldown = fastAttacksAreAllowed();
        this.delivering = new Delivery(attacker, damageMultiplier);
        try {
            for (Entity target : struck) {
                if (!target.isAlive()) {
                    continue;
                }
                if (hitsLandDuringTheHurtCooldown) {
                    target.invulnerableTime = 0;
                }
                attacker.doHurtTarget(target);
            }
        } finally {
            this.delivering = null;
        }
    }

    private List<Entity> targetsOf(ServerLevel level, PendingSwing swing) {
        CompanionEntity attacker = swing.attacker();
        List<Entity> struck = new ArrayList<>();
        Entity aimedAt = level.getEntity(swing.aimedTargetId());
        Vec3 eyes = attacker.getEyePosition();
        if (aimedAt != null && aimedAt.isAlive() && isAimedTargetStillInReach(attacker, aimedAt, eyes, swing.reach())) {
            struck.add(aimedAt);
        }
        Vec3 aim = aimedAt != null ? bodyToStrike(attacker, aimedAt, eyes).getBoundingBox().getCenter().subtract(attacker.position()) : attacker.getLookAngle();
        boolean sweepsSideways = swing.attack().hitbox() == WeaponAttributes.HitBoxShape.HORIZONTAL_PLANE;
        double halfAngle = SwingArc.halfAngleDegrees(sweepsSideways, swing.attack().angle());
        AABB searchBox = attacker.getBoundingBox().inflate(swing.reach() + 1.0D);
        for (LivingEntity bystander : level.getEntitiesOfClass(LivingEntity.class, searchBox)) {
            if (bystander == aimedAt || !WideSwingTargets.mayCatch(attacker, bystander)) {
                continue;
            }
            Entity body = BodyParts.isMadeOfParts(bystander) ? BodyParts.nearestWithin(bystander, eyes, swing.reach()).orElse(null) : bystander;
            if (body == null || distanceToHitbox(eyes, body) > swing.reach()) {
                continue;
            }
            AABB hitbox = body.getBoundingBox();
            Vec3 offset = hitbox.getCenter().subtract(attacker.position());
            if (!SwingArc.covers(aim.x, aim.z, offset.x, offset.z, hitbox.getXsize() / 2.0D, halfAngle)) {
                continue;
            }
            if (sweepsSideways && !SwingArc.sidewaysSlashReachesHeight(attacker.getY(), attacker.getEyeY(), hitbox.minY, hitbox.maxY)) {
                continue;
            }
            if (attacker.canSeeToStrike(bystander)) {
                struck.add(bystander);
            }
        }
        return struck;
    }

    private static Entity bodyToStrike(CompanionEntity attacker, Entity aimedAt, Vec3 eyes) {
        if (aimedAt instanceof LivingEntity creature && BodyParts.isMadeOfParts(creature)) {
            return attacker.bodyPartInReach(creature).orElse(aimedAt);
        }
        return aimedAt;
    }

    private static boolean isAimedTargetStillInReach(CompanionEntity attacker, Entity aimedAt, Vec3 eyes, double reach) {
        if (aimedAt instanceof LivingEntity living) {
            if (attacker.isWithinMeleeAttackRange(living)) {
                return true;
            }
            if (BodyParts.isMadeOfParts(living)) {
                return false;
            }
        }
        return distanceToHitbox(eyes, aimedAt) <= reach + AIMED_TARGET_GRACE;
    }

    private static double distanceToHitbox(Vec3 from, Entity entity) {
        AABB hitbox = entity.getBoundingBox();
        double x = Math.max(hitbox.minX, Math.min(from.x, hitbox.maxX));
        double y = Math.max(hitbox.minY, Math.min(from.y, hitbox.maxY));
        double z = Math.max(hitbox.minZ, Math.min(from.z, hitbox.maxZ));
        return from.distanceTo(new Vec3(x, y, z));
    }

    private static boolean fastAttacksAreAllowed() {
        ServerConfig settings = BetterCombatMod.config;
        return settings != null && settings.allow_fast_attacks;
    }

    private static float crowdedSwingShare(Mob attacker, int targetsHit) {
        ServerConfig settings = BetterCombatMod.config;
        if (settings == null || !settings.allow_reworked_sweeping) {
            return 1.0F;
        }
        AttributeInstance sweeping = attacker.getAttribute(Attributes.SWEEPING_DAMAGE_RATIO);
        double penaltyForgiven = sweeping != null ? sweeping.getValue() : 0.0D;
        return SwingArc.damageShare(
                targetsHit, settings.reworked_sweeping_extra_target_count, settings.reworked_sweeping_maximum_damage_penalty, penaltyForgiven);
    }

    private static double attacksPerSecondOf(Mob attacker) {
        AttributeInstance attackSpeed = attacker.getAttribute(Attributes.ATTACK_SPEED);
        return attackSpeed != null ? attackSpeed.getValue() : DEFAULT_ATTACKS_PER_SECOND;
    }

    private static void playSwingSound(ServerLevel level, Mob attacker, WeaponAttributes.Sound sound) {
        SoundEvent event = BetterCombatWeapons.soundEventOf(sound);
        if (event == null) {
            return;
        }
        float pitch = sound.pitch() + (attacker.getRandom().nextFloat() * 2.0F - 1.0F) * Math.max(0.0F, sound.randomness());
        level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), event, attacker.getSoundSource(), sound.volume(), pitch);
    }

    @Override
    public double meleeReach(Mob attacker) {
        if (this.disabled) {
            return 0.0D;
        }
        try {
            ItemStack weapon = attacker.getMainHandItem();
            long now = attacker.level().getGameTime();
            WeaponMemory memory = this.weaponMemories.computeIfAbsent(attacker, mob -> new WeaponMemory());
            if (memory.stack != weapon || now - memory.readAtGameTime > WEAPON_MEMORY_TICKS) {
                memory.stack = weapon;
                memory.readAtGameTime = now;
                memory.attributes = BetterCombatWeapons.attributesOf(weapon);
            }
            return BetterCombatWeapons.hasAttacks(memory.attributes) ? BetterCombatWeapons.reachOf(attacker, memory.attributes) : 0.0D;
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return 0.0D;
        }
    }

    @Override
    public boolean isDeliveringAnimatedHit() {
        return this.delivering != null;
    }

    @Override
    public float damageMultiplierAgainst(LivingEntity target) {
        Delivery delivery = this.delivering;
        return delivery == null ? 1.0F : delivery.damageMultiplier();
    }

    @Override
    public boolean isWindingUp(Mob attacker) {
        return this.pendingSwings.containsKey(attacker);
    }

    @Override
    public int animatedSwingCount(Mob attacker) {
        Combo combo = this.combos.get(attacker);
        return combo == null ? 0 : combo.swingCount;
    }

    @Override
    public String describeLastAnimatedAttack(Mob attacker) {
        Combo combo = this.combos.get(attacker);
        return combo == null ? "" : combo.lastAnimationId;
    }

    private void disable(Throwable failure) {
        if (this.disabled) {
            return;
        }
        this.disabled = true;
        this.pendingSwings.clear();
        this.delivering = null;
        CompanionCombat.uninstall(this);
        Dropzone.LOGGER.warn("[dropzone] Better Combat combat bridge failed and is disabled; companions fall back to vanilla attacks", failure);
    }
}
