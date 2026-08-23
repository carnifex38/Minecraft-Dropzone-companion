package com.dorosz.dropzone.ai;

import java.util.EnumSet;
import java.util.Optional;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.homebase.HomePositioning;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * M2 (Smart Dismissal) of the Home Base &amp; Companion Management System - Peter's own spec:
 * "Return to Home" should turn and walk away from the player, then vanish/teleport home once out
 * of sight or 24+ blocks away (Natural Dismissal); or, if genuinely unable to walk away at all
 * (boxed in), skip straight to the teleport (Instant Recall Fallback).
 *
 * Deliberately scoped to just the JOURNEY home - what the companion does once it arrives (idle
 * wandering, sleeping, duties) is explicitly M4's job (Idle Base Life), not this one. Revised
 * after live testing, though: the very first version of this goal left CompanionMode untouched
 * on arrival (still reading FOLLOW/STAY/WANDER exactly as the player last set it) and instead
 * suppressed re-following via a separate hidden "stationedAtHome" flag on CompanionEntity - which
 * worked, but meant the Behavior tab kept showing e.g. "Follow (current)" for a companion that
 * was deliberately not following, an honest-UI regression this mod otherwise avoids. Peter's own
 * follow-up ask was to fix that properly rather than patch around it further, so
 * vanishAndTeleport() now switches the companion into a real CompanionMode.HOME on arrival
 * instead - see that enum's own doc comment for why this is a genuinely new mode rather than
 * reusing STAY (which would sit-lock the companion, blocking self-defense and every future M4-M6
 * base duty). This still leaves M4 a clean surface to build on: `mode == HOME` is exactly the
 * hook it needs for "what does a companion living at its base actually do."
 *
 * Triggered by CompanionEntity.requestDismissal() (set by RequestDismissalPayload's handler when
 * "Return to Home" is clicked) - canUse() only PEEKS at isDismissalRequested() (not the
 * consuming form), specifically so a request that's eligible but doesn't actually win control
 * this tick (see priority note below) stays pending and gets re-checked next tick instead of
 * being silently dropped.
 *
 * Registered at priority 4, TIED with CompanionMeleeAttackGoal/CompanionRangedAttackGoal/
 * CompanionHealthEatingGoal - deliberate, not an oversight. Same-priority goals never preempt
 * each other (verified against real GoalSelector source earlier this project), so if the
 * companion is actively fighting when dismissal is requested, dismissal simply won't start until
 * the fight's own goal naturally releases control - "go home" shouldn't override active combat,
 * but SHOULD be able to preempt idle movement: CompanionFollowGoal(5)/CompanionWanderGoal(7) are
 * both higher priority numbers, so this cleanly interrupts either. Claims Flag.MOVE, Flag.LOOK.
 */
public class CompanionDismissalGoal extends Goal {
    /** Real vanilla DefaultRandomPos.getPosAway() search bounds - generous enough to plausibly
     *  clear the 24-block VANISH_DISTANCE below on its own, not so wide the companion wanders
     *  unreasonably far before an owner who's simply standing still ever loses sight of it. */
    private static final int WALK_AWAY_SEARCH_RADIUS = 20;
    private static final int WALK_AWAY_SEARCH_VERTICAL = 8;
    /** How many times start()/attemptWalkAway() rolls DefaultRandomPos.getPosAway() before
     *  concluding no valid destination exists at all - mirrors
     *  CompanionThreatSensor.ESCAPE_CANDIDATE_ATTEMPTS' own reasoning (the same real vanilla API,
     *  randomized per call, can miss a genuinely-available spot on any single roll). */
    private static final int MAX_DESTINATION_ATTEMPTS = 5;
    /** Bounds the retry loop for the transient-airborne-failure case (a real destination exists,
     *  moveTo() just hasn't succeeded yet) - same real PathNavigation.createPath() airborne-tick
     *  quirk this project has hit and fixed multiple times before (CompanionWeaponSelectionGoal,
     *  CompanionEmergencyRetreatGoal), same defense reused rather than a new one invented. */
    private static final int MAX_WALK_START_ATTEMPTS = 20;
    private static final double WALK_SPEED_MODIFIER = 1.0D;
    /** Peter's own number - "24+ blocks away" triggers the vanish, same as losing line of sight. */
    private static final double VANISH_DISTANCE = 24.0D;
    private static final double VANISH_DISTANCE_SQR = VANISH_DISTANCE * VANISH_DISTANCE;

    private final CompanionEntity companion;

    private boolean walkMoveSucceeded;
    private boolean walkAbandoned;
    private int walkAttemptTicks;
    private boolean dismissalComplete;

    public CompanionDismissalGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return this.companion.isDismissalRequested()
                && this.companion.getHomePos().isPresent()
                && this.companion.getOwner() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return !this.dismissalComplete;
    }

    @Override
    public void start() {
        this.companion.consumeDismissalRequest();
        this.walkMoveSucceeded = false;
        this.walkAbandoned = false;
        this.walkAttemptTicks = 0;
        this.dismissalComplete = false;
        this.attemptWalkAway();
    }

    /** Finds a real destination away from the owner and tries to start walking toward it -
     *  pulled out of start() so tick() can retry it on later ticks if the very first attempt
     *  fails to get the companion moving (see MAX_WALK_START_ATTEMPTS's own doc comment for why
     *  that can happen). A null destination after MAX_DESTINATION_ATTEMPTS rolls (Peter's own
     *  "enclosed indoors or trapped" case) or an exhausted walk-start retry both fall through to
     *  the exact same Instant Recall Fallback - vanishAndTeleport() right now, no separate walk
     *  ever attempted. */
    private void attemptWalkAway() {
        LivingEntity owner = this.companion.getOwner();
        if (owner == null) {
            this.walkAbandoned = true;
            this.vanishAndTeleport();
            return;
        }

        Vec3 destination = null;
        for (int attempt = 0; attempt < MAX_DESTINATION_ATTEMPTS && destination == null; attempt++) {
            destination = DefaultRandomPos.getPosAway(this.companion, WALK_AWAY_SEARCH_RADIUS, WALK_AWAY_SEARCH_VERTICAL, owner.position());
        }
        if (destination == null) {
            // Genuinely nowhere to walk away to - Peter's own "enclosed indoors or trapped" case.
            this.walkAbandoned = true;
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] dismissal attemptWalkAway: no valid destination found - Instant Recall");
            }
            this.vanishAndTeleport();
            return;
        }

        boolean moveStarted = this.companion.getNavigation().moveTo(destination.x, destination.y, destination.z, WALK_SPEED_MODIFIER);
        if (moveStarted) {
            this.walkMoveSucceeded = true;
        } else {
            this.walkAttemptTicks++;
            if (this.walkAttemptTicks >= MAX_WALK_START_ATTEMPTS) {
                this.walkAbandoned = true;
                if (DebugSettings.isCombatDebugEnabled()) {
                    Dropzone.LOGGER.info("[dropzone] dismissal attemptWalkAway: walk never started after {} attempts - Instant Recall", MAX_WALK_START_ATTEMPTS);
                }
                this.vanishAndTeleport();
            }
        }
    }

    @Override
    public void tick() {
        if (this.dismissalComplete) {
            return;
        }
        if (!this.walkMoveSucceeded) {
            if (!this.walkAbandoned) {
                this.attemptWalkAway();
            }
            return;
        }

        LivingEntity owner = this.companion.getOwner();
        if (owner == null) {
            this.vanishAndTeleport();
            return;
        }

        // Peter's own two exit conditions, checked every tick regardless of whether the
        // companion is still mid-walk or has already arrived at its chosen destination.
        boolean losBroken = !this.companion.getSensing().hasLineOfSight(owner);
        boolean farEnough = this.companion.distanceToSqr(owner) >= VANISH_DISTANCE_SQR;
        if (losBroken || farEnough) {
            this.vanishAndTeleport();
            return;
        }

        if (this.companion.getNavigation().isDone()) {
            // Reached the chosen destination without ever clearing LOS/distance (e.g. the owner
            // kept pace, or simply never lost sight over open ground) - pick a fresh destination
            // and keep trying, rather than idling in place right next to the owner.
            this.walkMoveSucceeded = false;
            this.attemptWalkAway();
        }
    }

    @Override
    public void stop() {
        this.companion.getNavigation().stop();
    }

    /** Shared by both the Natural (walked away first) and Instant (skipped straight here) paths -
     *  a particle+sound "poof" at the departure point, a same-dimension teleport to HomePos, then
     *  a second particle+sound burst at the arrival point for symmetry. Cross-dimension homes are
     *  explicitly out of scope for this milestone (a real, separate technical concern - dimension
     *  swap for a Mob needs its own re-registration machinery, not just a position change) - if
     *  HomePos's own dimension doesn't match the companion's current one, this logs and skips the
     *  teleport itself (still marks the goal done either way, rather than getting stuck retrying
     *  something that was never going to work). */
    private void vanishAndTeleport() {
        this.playVanishEffects(this.companion.position());

        Optional<BlockPos> homePos = this.companion.getHomePos();
        ResourceKey<Level> homeDimension = this.companion.getHomeDimension();
        if (homePos.isPresent() && homeDimension != null && homeDimension.equals(this.companion.level().dimension())) {
            BlockPos pos = HomePositioning.resolveSafeStandingPos(this.companion.level(), homePos.get());
            this.companion.teleportTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
            this.playVanishEffects(this.companion.position());
            // Switch into the real "stationed at base" mode now that arrival is confirmed - see
            // CompanionMode.HOME's own doc comment for why this replaced the earlier hidden-flag
            // design, and why it's not just setMode(STAY) (would sit-lock the companion, blocking
            // self-defense and every future M4-M6 base duty). This alone is also what stops
            // CompanionFollowGoal from immediately teleporting the companion right back to the
            // owner via vanilla's own FollowOwnerGoal safety net - see that goal's own class doc.
            this.companion.setMode(CompanionMode.HOME);
        } else if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] dismissal vanishAndTeleport: skipping teleport - HomePos dimension={} does not match current dimension={} (cross-dimension homes not yet supported)",
                    homeDimension, this.companion.level().dimension()
            );
        }

        this.dismissalComplete = true;
        this.companion.getNavigation().stop();
    }

    private void playVanishEffects(Vec3 pos) {
        if (this.companion.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 0.5D, pos.z, 12, 0.3, 0.3, 0.3, 0.02);
        }
        this.companion.level().playSound(null, BlockPos.containing(pos), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }
}
