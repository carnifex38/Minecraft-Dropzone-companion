package com.dorosz.dropzone.homebase;

import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * M3 (Death Handling &amp; Inventory Persistence) of the Home Base &amp; Companion Management
 * System - Peter's own spec: "Companion must NEVER drop inventory/gear on death - cancel default
 * death drops, teleport back to HomePos at 100% health with full inventory/equipment intact
 * instead." Only applies to a still-owned, tamed companion (the isTame() gate below) - a
 * released() companion (a later, separate ask) has deliberately opted OUT of this protection,
 * real death and real drops.
 *
 * Verified against real decompiled source: LivingEntity.die(DamageSource)'s very first line is
 * `if (CommonHooks.onLivingDeath(this, damageSource)) return;` - canceling the LivingDeathEvent
 * that fires there makes die() return before ANYTHING else runs (no dropAllDeathLoot()/
 * dropEquipment()/dropCustomDeathLoot(), no dead=true, no pose change, no death-animation
 * broadcast). Equipment/inventory protection is therefore automatic and free - the whole drop
 * chain lives inside the block a canceled event never reaches, and CompanionEntity's own separate
 * inventory field (hotbar/storage, distinct from the 6 vanilla equipment slots) was never wired
 * into any vanilla death-loot path to begin with. TamableAnimal's own patched die() also only
 * sends the owner vanilla's "Fido was slain by Zombie" message if (this.dead) - since a canceled
 * event leaves dead false, that message is suppressed for free too, which is exactly why this
 * class sends its own custom chat message instead.
 *
 * Real vanilla Totem-of-Undying protection (checkTotemDeathProtection, runs BEFORE die()/this
 * event is even reached) explicitly refuses to help against damage sources where
 * damageSource.is(DamageTypeTags.BYPASSES_INVULNERABILITY) (e.g. /kill, void/out-of-world damage)
 * - mirroring that same exclusion here keeps /kill and the void as genuine ways to remove a
 * companion, rather than making it unconditionally unkillable.
 *
 * Same shape as BlockAssignmentListener - @EventBusSubscriber(modid = Dropzone.MODID) with no
 * bus = (LivingDeathEvent isn't an IModBusEvent, so it's routed to NeoForge.EVENT_BUS
 * automatically - same reasoning BlockAssignmentListener's own doc comment already documents for
 * this NeoForge version). No Dropzone.java registration needed - annotation-driven discovery,
 * same confirmed precedent.
 */
@EventBusSubscriber(modid = Dropzone.MODID)
public final class CompanionDeathRecoveryListener {
    private CompanionDeathRecoveryListener() {}

    @SubscribeEvent
    static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof CompanionEntity companion)) {
            return;
        }
        if (!companion.isTame()) {
            // Released companions (CompanionEntity.release()) are no longer protected - Peter's
            // own explicit ask: once released, it can genuinely be killed (real drops via
            // getEquipmentDropChance()/dropCustomDeathLoot(), real removal). This whole "never
            // die" mechanic exists ONLY for a still-owned, tamed companion.
            return;
        }
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            // Only handle the authoritative half - same idiom BlockAssignmentListener's own doc
            // comment establishes for this codebase. Load-bearing here, not defensive
            // boilerplate: once real death is allowed to proceed (the BYPASSES_INVULNERABILITY
            // case below), the client re-fires LivingDeathEvent locally too (handleEntityEvent's
            // death-animation sync calls setHealth(0)+die() again on each nearby client) - this
            // guard keeps that re-fire from ever reaching the logic below a second time.
            return;
        }
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // Real vanilla totem exclusion - /kill, void damage, etc. still genuinely kill the
            // companion rather than it becoming a permanently unkillable entity.
            return;
        }

        event.setCanceled(true);
        companion.setHealth(companion.getMaxHealth());
        // Both needed, not just the target: HurtByTargetGoal (which CompanionSelfDefenseGoal
        // extends) retargets off getLastHurtByMob()/its own timestamp, not getTarget() - leaving
        // it set would make the companion instantly snap back onto whatever just "killed" it the
        // moment it revives. CompanionDefendOwnerGoal/CompanionAssistOwnerGoal read the OWNER's
        // hurt state, not the companion's own, so neither needs touching here.
        companion.setTarget(null);
        companion.setLastHurtByMob(null);

        playRevivalEffects(serverLevel, companion.position());

        Optional<BlockPos> homePos = companion.getHomePos();
        ResourceKey<Level> homeDimension = companion.getHomeDimension();
        boolean teleported = homePos.isPresent() && homeDimension != null
                && homeDimension.equals(companion.level().dimension());
        if (teleported) {
            // Mirrors CompanionDismissalGoal.vanishAndTeleport()'s own HomePos/dimension check
            // and cross-dimension skip exactly - no valid same-dimension home just means no
            // teleport, never a stuck state. Deliberately NOT gated on getOwner() != null the way
            // CompanionDismissalGoal.canUse() is - an unresolvable owner is a real reason to skip
            // a requested Dismissal, but must never be a reason to let inventory/gear drop, which
            // is this milestone's one hard, unconditional requirement.
            BlockPos pos = HomePositioning.resolveSafeStandingPos(companion.level(), homePos.get());
            companion.teleportTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
            playArrivalEffects(serverLevel, companion.position());
            // Same "stationed at base" mode CompanionDismissalGoal switches to on arrival (M2) -
            // see CompanionMode.HOME's own doc comment for why this isn't STAY (would sit-lock
            // the companion, blocking self-defense) and why it matters here too (a freshly
            // revived FOLLOW-mode companion would otherwise immediately try to path right back
            // toward whatever just killed it).
            companion.setMode(CompanionMode.HOME);
        }

        if (companion.getOwner() instanceof ServerPlayer ownerPlayer) {
            ownerPlayer.displayClientMessage(Component.literal(teleported
                    ? "Your companion was defeated, but made it home to recover!"
                    : "Your companion was defeated, but recovered!"), false);
        }
    }

    /** "Survived a killing blow" - deliberately distinct from CompanionDismissalGoal's own vanish
     *  effects (ParticleTypes.POOF + SoundEvents.ENDERMAN_TELEPORT, which mean "walked away").
     *  Reuses vanilla's own real language for exactly this moment instead. */
    private static void playRevivalEffects(ServerLevel serverLevel, Vec3 pos) {
        serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y + 0.5D, pos.z, 20, 0.4, 0.4, 0.4, 0.05);
        serverLevel.playSound(null, BlockPos.containing(pos), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    /** Same POOF arrival-burst convention CompanionDismissalGoal already uses on its own
     *  teleport-home arrival. */
    private static void playArrivalEffects(ServerLevel serverLevel, Vec3 pos) {
        serverLevel.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 0.5D, pos.z, 12, 0.3, 0.3, 0.3, 0.02);
        serverLevel.playSound(null, BlockPos.containing(pos), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }
}
