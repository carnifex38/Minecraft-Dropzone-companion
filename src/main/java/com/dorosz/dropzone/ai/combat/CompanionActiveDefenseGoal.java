package com.dorosz.dropzone.ai.combat;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;

/**
 * Generalizes Kiting Mode's own "hit whichever hostile is actually closest to my collision box,
 * not just my primary target" reflex to ORDINARY combat (1-2 hostiles, below Kiting's own
 * SWARM_ENTER_COUNT=3 threshold) - Peter's own ask: "when in normal combat it should know to
 * switch to hit a target that is closest and had hit it the companion... if there is a target
 * that can still reach the companion it should know to engage once it gets close enough."
 *
 * Real gap this fixes: CompanionMeleeAttackGoal is a thin wrapper over vanilla MeleeAttackGoal,
 * which only ever chases/swings at companion.getTarget() - a single, fixed target. Once the
 * companion is retaliating against hostile A (CompanionSelfDefenseGoal holding the target-
 * selector's priority-3 slot), real vanilla TargetGoal.canContinueToUse() (verified against
 * decompiled source while building the earlier reachability work) keeps affirming hostile A as
 * the target for as long as it's alive/in-range/seen - a NEW hit from a DIFFERENT hostile B does
 * NOT re-trigger CompanionSelfDefenseGoal.canUse() (only asked while NOT already running), so the
 * companion just keeps chasing A while B gets free hits in, and even if B walks up and stands
 * right next to the companion without landing a hit yet, nothing about ordinary combat reacts to
 * it at all until it either hits the companion (triggering a full target swap to it) or the
 * companion happens to kill A first.
 *
 * Deliberately does NOT touch companion.getTarget() at all - same design choice Kiting itself
 * already made and Peter already confirmed feels right there: this only ever adds an extra swing
 * against a DIFFERENT, already-adjacent, currently-chasing hostile, while whatever is already
 * chasing/facing the primary target (CompanionMeleeAttackGoal, CompanionKitingGoal, or nothing at
 * all) keeps doing exactly what it was already doing. This directly satisfies both of Peter's own
 * points without the added risk of a full primary-target swap: the swing itself goes to whichever
 * hostile is closest and actively chasing, and since this runs unthrottled every tick, a chasing
 * hostile gets engaged the instant it's close enough - no need to wait for it to land a hit first.
 * If a real "abandon the old target and fully chase the new closer one" behavior turns out to be
 * what's actually wanted after testing this, that is a bigger, separate change - flagged here
 * rather than guessed at, since Kiting's own precedent (swing at nearest without ever touching the
 * primary) is the safer, already-proven default to start from.
 *
 * No flags at all (mirrors CompanionWeaponSelectionGoal/CompanionTargetReachabilityGoal's own
 * precedent exactly - a side-effecting reflex, not an ongoing behavior, canUse() always returns
 * false so this never actually "runs" and never competes with anything for MOVE/LOOK). Explicitly
 * skips while the companion isAggressive() - the exact same real vanilla Mob flag
 * CompanionKitingGoal itself sets true/false across its own active lifetime (start()/stop()) -
 * specifically to avoid a double-attack: Kiting already runs this identical "hit nearest chaser
 * in range" logic itself every tick once 3+ chasers are present, and without this guard both
 * goals could independently call doHurtTarget() on the same hostile the same tick.
 *
 * Deliberately melee-only (canWieldMelee(), mirroring CompanionMeleeAttackGoal/
 * CompanionKitingGoal's own identical gate) - a RANGED-profile companion already has its own
 * kiting-equivalent via vanilla RangedBowAttackGoal, and this goal forcing a melee swing onto it
 * would contradict that profile's own "never melees" spec. Requires getTarget() != null, same
 * "one gate to keep in sync" reasoning already established for Kiting - only DEFENSIVE+ stances
 * ever populate a target at all.
 *
 * Deliberately uses a small, fixed scan radius (SCAN_RADIUS) rather than
 * CompanionThreatSensor.MELEE_THREAT_RADIUS (24.0) - every candidate here must already be within
 * real melee attack range to ever matter, so a small box keeps the per-tick entity scan cheap
 * (this goal runs completely unthrottled, every tick, on purpose - no pathfind is ever needed
 * here, since "already within melee range" IS the reachability proof, the exact same
 * already-adjacent shortcut CompanionThreatSensor.canReachByMelee() itself relies on).
 */
public class CompanionActiveDefenseGoal extends Goal {
    /** Comfortably covers real melee attack range (Attributes.ENTITY_INTERACTION_RANGE, ~3
     *  blocks by default) plus both entities' own hitbox radii - generous margin, still a tiny
     *  scan box, cheap enough to run every tick with no throttle. */
    private static final double SCAN_RADIUS = 6.0D;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    public CompanionActiveDefenseGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    @Override
    public boolean canUse() {
        if (this.companion.getTarget() == null || this.companion.isAggressive() || !this.canWieldMelee() || !this.companion.isAttackReady()) {
            return false;
        }
        Monster nearest = this.findNearestAdjacentChaser();
        if (nearest != null) {
            this.companion.swing(InteractionHand.MAIN_HAND);
            this.companion.doHurtTarget(nearest);
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] activeDefense attack: target={} primary={}", nearest, this.companion.getTarget());
            }
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        // Everything already happened as a side effect inside canUse() - same reasoning as
        // CompanionWeaponSelectionGoal/CompanionTargetReachabilityGoal, nothing left to run.
        return false;
    }

    /** Nearest hostile OTHER than the primary target that is currently chasing the companion
     *  (hostile.getTarget() == companion, the same real vanilla alert-propagation "chasing"
     *  signal Kiting's own swarm detection relies on) AND already within real melee attack range
     *  right now. Excludes the primary target deliberately - CompanionMeleeAttackGoal (or
     *  CompanionKitingGoal, though that case is already ruled out by the isAggressive() guard
     *  above) already owns attacking it; including it here risks a double doHurtTarget() call
     *  against the same entity on the same tick. */
    @Nullable
    private Monster findNearestAdjacentChaser() {
        LivingEntity primary = this.companion.getTarget();
        Monster nearest = null;
        double nearestDistanceSqr = Double.MAX_VALUE;
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(SCAN_RADIUS)) {
            Monster hostile = reading.hostile();
            if (hostile == primary
                    || hostile.getTarget() != this.companion
                    || !reading.hasLineOfSight()
                    || !this.companion.isWithinMeleeAttackRange(hostile)) {
                continue;
            }
            if (reading.distanceSqr() < nearestDistanceSqr) {
                nearestDistanceSqr = reading.distanceSqr();
                nearest = hostile;
            }
        }
        return nearest;
    }

    /** Mirrors CompanionMeleeAttackGoal/CompanionKitingGoal's own canWieldMelee() exactly. */
    private boolean canWieldMelee() {
        return this.companion.getProfile() != CombatProfile.RANGED
                && !CompanionEntity.isRangedWeapon(this.companion.getItemBySlot(EquipmentSlot.MAINHAND));
    }
}
