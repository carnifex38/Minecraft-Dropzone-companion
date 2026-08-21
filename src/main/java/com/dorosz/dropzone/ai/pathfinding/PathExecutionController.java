package com.dorosz.dropzone.ai.pathfinding;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Physically carries the mob across a gap-jump edge once the path contains one.
 *
 * First pass at this used vanilla's Frog long-jump solver (LongJumpUtil) to compute an exact
 * aimed launch vector - technically correct (it has a real collision-checked arc), but it
 * looked wrong: an aimed ballistic lob doesn't read as "running and jumping" the way a player
 * clearing the same gap would.
 *
 * Replaced with the approach Baritone itself uses (read directly from
 * github.com/cabaletta/baritone's MovementParkour.java for reference, since it's exactly this
 * problem solved for real player-like parkour): don't compute a custom launch velocity at all.
 * Keep steering the mob toward the far target the whole time - already happens via vanilla's
 * own MoveControl, untouched here - so it naturally builds walking momentum approaching the
 * edge, then just trigger one normal jump (mob.getJumpControl().jump(), the same ~0.42
 * vertical velocity every mob already has) right as it's about to step off. Existing horizontal
 * momentum plus vanilla's own air control carries it the rest of the way, same as a running
 * player jump - not a solved trajectory.
 *
 * Because this relies on momentum/timing rather than a guaranteed-clear solved arc, a jump can
 * fail to land cleanly even when CompanionNodeEvaluator's search-time checks accepted it (those
 * are a cheap approximation, not a guarantee - see that class). This controller detects that by
 * checking where the mob actually lands, and reports failure back to CompanionPathNavigation so
 * it can force a fresh path computation - CompanionNodeEvaluator's JumpFailureTracker then
 * steers the new search away from the exact same edge, rather than retrying it forever.
 *
 * Pure momentum (sprinting during the approach, otherwise no velocity manipulation at all)
 * turned out unreliable even for short 1-2 block gaps - the required speed to clear a gap
 * within a normal jump's ~10 airborne ticks can exceed sprint speed for some of these
 * distances, and depending on exactly where the trigger fires there wasn't always a
 * consistent, sufficient run-up. So this now also tops up the horizontal velocity at the
 * instant of takeoff to at least a computed minimum toward the landing spot (see
 * MIN_HORIZONTAL_SPEED_PER_BLOCK below) - blending with whatever momentum already exists
 * rather than replacing it with a fully solved trajectory (that was the first version of this
 * class, and it looked like an aimed lob rather than a running jump). This also incidentally
 * fixes misaligned jumps: the boost direction is always computed straight from takeoff to the
 * intended landing block, not from whatever direction the mob happened to be facing/drifting.
 *
 * Also does one more thing search-time validation structurally can't guarantee: right before
 * actually committing to a jump, it re-checks for real solid ground under the intended landing
 * spot using the mob's live world (not CompanionNodeEvaluator's point-in-time search snapshot).
 * This is the last line of defense against ever launching the mob toward what would be a long,
 * potentially lethal fall - it doesn't matter whether the bad candidate came from a subtle gap
 * in the search-time checks or something else entirely; nothing gets to actually jump without
 * passing this live check immediately beforehand.
 */
public class PathExecutionController {
    /**
     * How far past the takeoff node's center the mob must have already walked, while still
     * grounded, before triggering the jump - gives it a little committed run-up rather than a
     * standing jump from a dead stop right at the block center.
     */
    private static final double MIN_RUNUP_DISTANCE_SQR = 0.35D * 0.35D;
    /** How close to the intended landing node counts as "made it" rather than a failed jump. */
    private static final double LANDING_SUCCESS_RADIUS_SQR = 1.2D * 1.2D;
    /**
     * Vertical physics constants for a normal (non-flying) mob, pulled directly from decompiled
     * LivingEntity.java rather than guessed - used to simulate how long a jump stays airborne
     * for a given net height drop, so a descending jump gets its own accurate airtime instead
     * of reusing the same-height figure (see assumedAirborneTicks below for why that matters).
     * GRAVITY matches LivingEntity.DEFAULT_BASE_GRAVITY exactly; VERTICAL_DRAG matches the
     * 0.98F multiplier LivingEntity.travel() applies to vertical velocity each tick in its
     * normal (non-water/lava/elytra) ground-or-air branch; JUMP_INITIAL_VERTICAL_VELOCITY
     * matches this file's own long-standing "~0.42" figure for a standard mob jump.
     */
    private static final double GRAVITY = 0.08D;
    private static final double VERTICAL_DRAG = 0.98D;
    private static final double JUMP_INITIAL_VERTICAL_VELOCITY = 0.42D;
    /**
     * Derates the simulated airtime the same way the original hand-tuned ASSUMED_AIRBORNE_TICKS
     * constant (8.0, replaced by the simulation below) related to the real observed ~10-11 tick
     * same-height arc: deliberately a bit under the true airtime, so the computed minimum speed
     * comes out slightly high rather than slightly short - safer to overshoot a landing block
     * than fall short into the gap. Cross-checked, not just carried over on faith: simulating a
     * same-height (drop=0) jump below gives ~10 ticks, and 10 * 0.8 = 8.0 reproduces the
     * original constant exactly, good evidence the simulation model itself is accurate.
     */
    private static final double AIRBORNE_TICKS_SAFETY_MARGIN = 0.8D;
    /**
     * How far above the computed minimum required speed the mob's existing momentum is allowed
     * to carry it into a jump before it gets capped back down. Without a ceiling here, the
     * velocity-floor boost below only ever protects against too SLOW an approach, not too fast
     * one - reported as reliable climbing up a course (naturally slower approach, reliably
     * floored up to exactly the right speed) but overshooting on the way back down the same
     * course (more room to build real sprint speed on that approach, so it was already above
     * the floor and launched unmodified at whatever excess speed it had).
     */
    private static final double MAX_SPEED_FACTOR = 1.25D;
    /**
     * Hard cutoff (in ticks) on how long a triggered jump is allowed to stay airborne before
     * it's declared a failure outright, regardless of onGround(). Without this, a jump that
     * sails past its intended landing platform just keeps falling - and kept falling - until it
     * eventually hits SOME solid ground, however far below and however far off course that ends
     * up being (observed: a same-height-intended 4.24-block jump landed 4 Y-levels down and
     * ~10 blocks away after missing its platform). More than double the real full jump arc
     * (~10-11 ticks for a same-height landing), so it never cuts off a legitimate jump early -
     * only bounds the worst case once something has already gone wrong.
     */
    private static final int MAX_AIRBORNE_TICKS = 24;

    private final Mob mob;
    private final JumpFailureTracker failureTracker;
    private boolean jumpTriggered;
    @Nullable
    private BlockPos jumpFrom;
    @Nullable
    private BlockPos jumpTo;
    /**
     * Set to the landing spot right when a jump resolves successfully; cleared as soon as it's
     * either consumed (a following jump triggers off it) or the mob does anything other than
     * immediately attempt another jump from that exact spot (see the currentIsJump==false
     * branch below). Lets the very next jump edge skip the run-up requirement below when it
     * takes off from precisely where the last jump landed - see that check for why.
     */
    @Nullable
    private BlockPos lastLandingPos;
    /** How many ticks the current triggered jump has been airborne - see MAX_AIRBORNE_TICKS. */
    private int jumpAirborneTicks;

    public PathExecutionController(Mob mob, JumpFailureTracker failureTracker) {
        this.mob = mob;
        this.failureTracker = failureTracker;
    }

    /**
     * Call once per tick, after the navigation's normal tick()/followThePath() logic.
     *
     * @return true if a jump just failed to land near its target - the caller should force a
     *         fresh path computation (e.g. via PathNavigation.stop()), since the failed edge is
     *         now temporarily blacklisted and won't just be proposed again immediately.
     */
    public boolean tick(@Nullable Path path) {
        if (this.jumpTriggered) {
            if (this.mob.onGround()) {
                this.jumpTriggered = false;
                this.jumpAirborneTicks = 0;
                this.mob.setSprinting(false);

                // Kill ALL residual horizontal momentum on landing. This used to keep 10%
                // (matching vanilla's own LongJumpMidJump.stop() for Frog), but that was still
                // enough to slide the mob off a small (e.g. 1-block) landing platform before it
                // could stabilize - reported as "overshoot or slides off the single block it
                // lands on" even after the chained-jump run-up bypass below. The next jump's
                // speed comes entirely from the velocity-floor boost computed fresh at trigger
                // time (see further down), never from momentum carried out of a landing, so
                // there's no benefit to keeping any of it - only downside on tight platforms.
                this.mob.setDeltaMovement(0.0, this.mob.getDeltaMovement().y, 0.0);

                Vec3 targetCenter = Vec3.atBottomCenterOf(this.jumpTo);
                double landedDistance = Math.sqrt(this.mob.position().distanceToSqr(targetCenter));
                boolean landedOk = landedDistance * landedDistance <= LANDING_SUCCESS_RADIUS_SQR;
                if (DebugSettings.isPathDebugEnabled()) {
                    Dropzone.LOGGER.info(
                            "[dropzone] jump landed {}: from={} to={} actualPos={} distanceFromTarget={}",
                            landedOk ? "OK" : "FAILED",
                            this.jumpFrom, this.jumpTo,
                            this.mob.position(), String.format("%.2f", landedDistance)
                    );
                }
                setDebugStatus((landedOk ? "Landed OK, " : "MISSED! ") + String.format("%.2fm off target", landedDistance));
                if (!landedOk) {
                    this.failureTracker.recordFailure(this.jumpFrom, this.jumpTo);
                    return true;
                }

                // Snap onto the landing block's actual center. LANDING_SUCCESS_RADIUS_SQR (1.2
                // blocks) is deliberately forgiving of imprecise real physics - but "close
                // enough to count as landed" can still mean touching down right at the edge of
                // a small platform (a 1-block-wide target has only ~0.5 blocks of margin from
                // center to any edge in the first place), which is exactly what left no safe
                // room for a following chained jump. Re-centering costs nothing once a landing
                // is already accepted as successful - it can only move the mob toward safer
                // footing, never off of it.
                this.mob.setPos(targetCenter.x, this.mob.getY(), targetCenter.z);

                // Remember where this jump landed so an immediately-following chained jump
                // (see currentIsJump handling below) knows it's taking off from a spot the mob
                // JUST arrived at via a jump, not one it walked up to normally.
                this.lastLandingPos = this.jumpTo;
                return false;
            }

            // Still airborne. Tried forcibly reasserting the launch velocity every tick here
            // (to stop vanilla's own mid-air steering from adding to it) - that backfired badly:
            // it also cancels the natural air-drag decay a normal flight relies on, so once a
            // jump overshot its platform and kept falling, it kept traveling at full undecayed
            // speed the entire time, turning a modest miss into flying ~10 blocks off course and
            // 4 Y-levels down before finally hitting ground. Left alone (just the one-time
            // launch velocity from the trigger point, same as originally), natural decay at
            // least self-limits how far a missed jump can travel. The real fix for excess
            // mid-air acceleration is setSprinting(false) firing immediately at trigger time
            // (done below, not waiting for landing) rather than fighting it every tick here.
            //
            // What IS still needed, and wasn't there before: a hard bound on how long we'll
            // wait for onGround() at all - see MAX_AIRBORNE_TICKS. A jump that's genuinely
            // missed its platform should fail fast, not be allowed to keep falling indefinitely
            // in whatever direction it happens to still be drifting.
            //
            // Also reset accumulated fall distance every tick while a jump we triggered is in
            // progress. Found via the log, not guessed: one of these jumps landed 4 Y-levels
            // below its intended (same-Y) target and the mob actually DIED - "hit the ground
            // too hard" - before our own onGround()-gated landing check ever got a chance to
            // detect the miss and force a repath. Vanilla applies fall damage automatically the
            // instant a falling entity collides with the ground, based on however much
            // fallDistance has accumulated - that happens as part of the entity's own physics
            // step, which our controller can't intercept or veto after the fact. Keeping
            // fallDistance reset to ~0 for the whole controlled flight means whatever actually
            // caused this specific edge to be misjudged (still not fully understood - the
            // search-time WALKABLE/gap checks accepted it, but the real landing was much lower
            // than assumed), it can now only ever fail cleanly (repath) instead of killing the
            // companion outright. This doesn't fix why the edge is unreliable, only makes an
            // unreliable landing survivable regardless of cause.
            this.mob.resetFallDistance();
            this.jumpAirborneTicks++;
            if (this.jumpAirborneTicks > MAX_AIRBORNE_TICKS) {
                this.jumpTriggered = false;
                this.jumpAirborneTicks = 0;
                this.mob.setSprinting(false);
                if (DebugSettings.isPathDebugEnabled()) {
                    Dropzone.LOGGER.info(
                            "[dropzone] jump ABORTED (airborne too long, likely missed): from={} to={} "
                                    + "mobPos={}",
                            this.jumpFrom, this.jumpTo, this.mob.position()
                    );
                }
                setDebugStatus("MISSED! (still falling after " + MAX_AIRBORNE_TICKS + " ticks)");
                this.failureTracker.recordFailure(this.jumpFrom, this.jumpTo);
                return true;
            }
            return false;
        }

        if (path == null || path.isDone()) {
            this.mob.setSprinting(false);
            setDebugStatus(null);
            return false;
        }

        int nextIndex = path.getNextNodeIndex();
        boolean currentIsJump = isJumpEdge(path, nextIndex);
        // Look one node ahead too: by the time the CURRENT segment is recognized as the jump
        // edge, the mob has already arrived at the takeoff tile - starting to sprint only then
        // leaves it well under a block of room to actually accelerate before MIN_RUNUP_DISTANCE
        // fires, nowhere near enough to reach real sprint speed (reported as "would need to
        // sprint to reach" - the mechanism was firing, just far too late to matter). Sprinting
        // one full node earlier, during the ordinary walk INTO the takeoff tile, gives it real
        // distance to build speed before it matters.
        boolean nextIsJump = isJumpEdge(path, nextIndex + 1);
        this.mob.setSprinting(currentIsJump || nextIsJump);

        if (!currentIsJump) {
            // Not immediately attempting another jump this tick - any "just landed from a jump"
            // credit expires here rather than lingering to (incorrectly) waive the run-up check
            // on some later, unrelated jump edge reached after ordinary walking in between.
            this.lastLandingPos = null;
            if (nextIsJump) {
                setDebugStatus("Sprinting toward jump...");
            } else {
                setDebugStatus(null);
            }
            return false; // not on the jump edge itself yet - just walking (now sprinting) toward it
        }

        Node from = path.getNode(nextIndex - 1);
        Node to = path.getNode(nextIndex);

        if (!this.mob.onGround()) {
            return false; // mid-air already (e.g. still falling from a previous step) - wait to land
        }

        BlockPos candidateFrom = new BlockPos(from.x, from.y, from.z);
        BlockPos candidateTo = new BlockPos(to.x, to.y, to.z);
        Vec3 takeoffCenter = Vec3.atBottomCenterOf(candidateFrom);
        Vec3 landingCenter = Vec3.atBottomCenterOf(candidateTo);
        double distFromTakeoffSqr = this.mob.position().distanceToSqr(takeoffCenter);

        // A jump that takes off from exactly where the previous jump just landed can't be held
        // to the normal run-up requirement below - on a small landing platform (the common case
        // for a chained multi-jump sequence) there may be well under 0.35 blocks of room between
        // the landing spot and the next edge before the mob is already hanging off the far side.
        // The actual gap-clearing speed comes from the velocity-floor boost further down
        // (computed straight from takeoff to landing, independent of how much run-up was
        // walked), not from this distance check - it exists purely so a jump reached via normal
        // walking doesn't look like a standing jump from a dead stop. That cosmetic reasoning
        // doesn't apply here, so skip it and let the jump trigger as soon as physically possible.
        boolean chainedFromLastLanding = candidateFrom.equals(this.lastLandingPos);

        if (!chainedFromLastLanding && distFromTakeoffSqr < MIN_RUNUP_DISTANCE_SQR) {
            // Hasn't walked far enough past the takeoff block's center yet - jumping now would
            // be a standing jump with no run-up. MoveControl (steering toward the far target,
            // unchanged) will keep carrying it forward; check again next tick.
            setDebugStatus("Building run-up...");
            return false;
        }

        if (this.mob.position().distanceToSqr(landingCenter) < distFromTakeoffSqr) {
            // Already closer to the LANDING than the takeoff - this edge has effectively
            // already been crossed (e.g. path.getNextNodeIndex() hasn't advanced past it yet,
            // even though the mob just walked or jumped across it), so "far from the takeoff
            // center" here means "already on the far side", not "built up a run-up". Without
            // this check, a fresh jump could get re-triggered from the wrong side of the gap
            // right after landing - the likely cause of back-to-back jump sequences failing
            // (the second jump launching from a bad position/state right after the first).
            if (DebugSettings.isPathDebugEnabled()) {
                Dropzone.LOGGER.info(
                        "[dropzone] jump SKIPPED (already past this edge): from={} to={} mobPos={}",
                        candidateFrom, candidateTo, this.mob.position()
                );
            }
            setDebugStatus("Already past edge, waiting...");
            return false;
        }

        // Live safety veto: verify solid ground genuinely exists directly beneath the intended
        // landing spot RIGHT NOW, in the real world, not the point-in-time search snapshot.
        // Mirrors the same solid-ground check vanilla's own LongJumpToRandomPos uses to accept a
        // landing spot. If this fails, treat it exactly like a failed jump (blacklist + force a
        // repath) without ever actually launching the mob - better to look briefly indecisive
        // than to send it over a real drop.
        BlockPos groundBelowLanding = candidateTo.below();
        if (!this.mob.level().getBlockState(groundBelowLanding).isSolidRender(this.mob.level(), groundBelowLanding)) {
            this.failureTracker.recordFailure(candidateFrom, candidateTo);
            return true;
        }

        // Snap onto the takeoff block's exact center right before committing to the jump - the
        // MIN_RUNUP check above only guarantees SOME distance past center, not that it's in the
        // right direction. Found via the log: a jump that consistently failed (bit-for-bit
        // identical wrong landing every single attempt, not just occasionally - a strong signal
        // this was a deterministic geometry problem, not physics variance) always triggered
        // from a position offset toward the mob's PREVIOUS approach direction, which for a
        // sharp inside-corner course turn (confirmed from a screenshot) could be close to
        // perpendicular to the direction this jump actually needs to launch in - explicit
        // facing (added last round) points the mob the right way, but doesn't fix an
        // off-axis STARTING position that's already partway toward a wall corner instead of
        // centered on the straight line to the target. Mirrors the landing-snap pattern already
        // used below on arrival - same reasoning, just applied at the other end of the jump.
        this.mob.setPos(takeoffCenter.x, this.mob.getY(), takeoffCenter.z);

        // Clamp horizontal velocity toward the landing spot into [requiredSpeed, maxSpeed],
        // rather than only ever flooring it up - blends with (doesn't flatly replace)
        // whatever momentum sprinting already built up as long as it's already in a safe range,
        // but no longer lets an unusually fast approach (e.g. more room to build sprint speed
        // on a downhill leg of a course) carry straight through uncapped and overshoot.
        double dx = candidateTo.getX() - candidateFrom.getX();
        double dz = candidateTo.getZ() - candidateFrom.getZ();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
        // CompanionNodeEvaluator only ever generates same-Y or descending jump candidates
        // (never ascending), so this is always >= 0 - a genuine height drop, not a rise.
        int dropHeight = candidateFrom.getY() - candidateTo.getY();
        double assumedAirborneTicks = simulateAirborneTicks(dropHeight) * AIRBORNE_TICKS_SAFETY_MARGIN;
        double requiredSpeed = horizontalDistance / assumedAirborneTicks;
        double maxSpeed = requiredSpeed * MAX_SPEED_FACTOR;
        double dirX = dx / horizontalDistance;
        double dirZ = dz / horizontalDistance;
        Vec3 currentVelocity = this.mob.getDeltaMovement();
        double currentSpeedTowardTarget = currentVelocity.x * dirX + currentVelocity.z * dirZ;
        double clampedSpeed = Math.min(Math.max(currentSpeedTowardTarget, requiredSpeed), maxSpeed);
        this.mob.setDeltaMovement(dirX * clampedSpeed, currentVelocity.y, dirZ * clampedSpeed);

        // Face the jump direction explicitly, the same way vanilla's own controlled leaps do
        // (e.g. Frog's long jump via LongJumpUtil) - don't just rely on whatever direction the
        // mob happened to be facing from its approach. Found via the log: a same-distance
        // same-speed jump landed reliably (~0.3-0.5m off) in one direction but consistently
        // missed badly (4 Y-levels short) in the other - the only real difference was
        // currentSpeedTowardTarget near zero in the failing direction, meaning the mob arrived
        // at the takeoff node with barely any existing momentum/heading toward THIS edge's
        // direction (likely approaching from a differently-angled previous segment). Even
        // though setDeltaMovement sets the real physics velocity directly, vanilla's own
        // per-tick movement resolution still factors in facing for other things (e.g. residual
        // AI steering input, animation-adjacent behavior) - a "cold", misaligned launch let
        // that diverge from the intended straight line, a "warm" already-aligned one didn't.
        // Same formula LookControl.getYRotD() uses internally.
        float jumpYaw = (float) (Mth.atan2(dz, dx) * 180.0F / (float) Math.PI) - 90.0F;
        this.mob.setYRot(jumpYaw);
        this.mob.setYHeadRot(jumpYaw);

        // Stop sprinting right now, rather than waiting until landing - removes the sprint
        // speed-attribute bonus from whatever limited mid-air steering vanilla's own MoveControl
        // still applies during the flight, without touching (and thereby cancelling) the
        // natural air-drag decay a normal flight relies on - see the airborne-tick handling
        // above for why fighting that decay directly backfired.
        this.mob.setSprinting(false);

        boolean boosted = currentSpeedTowardTarget < requiredSpeed;
        boolean capped = currentSpeedTowardTarget > maxSpeed;
        if (DebugSettings.isPathDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] jump triggered: from={} to={} horizontalDistance={} dropHeight={} "
                            + "assumedAirborneTicks={} requiredSpeed={} maxSpeed={} currentSpeedTowardTarget={} "
                            + "launchSpeed={} boosted={} capped={} mobPos={}",
                    candidateFrom, candidateTo,
                    String.format("%.2f", horizontalDistance), dropHeight,
                    String.format("%.2f", assumedAirborneTicks), String.format("%.3f", requiredSpeed),
                    String.format("%.3f", maxSpeed), String.format("%.3f", currentSpeedTowardTarget),
                    String.format("%.3f", clampedSpeed), boosted, capped,
                    this.mob.position()
            );
        }
        setDebugStatus(String.format(
                "JUMP! dist=%.1f req=%.2f cur=%.2f%s",
                horizontalDistance, requiredSpeed, currentSpeedTowardTarget,
                boosted ? " (boosted)" : capped ? " (capped)" : ""
        ));

        this.lastLandingPos = null; // consumed, if this was a chained jump
        this.jumpFrom = candidateFrom;
        this.jumpTo = candidateTo;
        this.jumpAirborneTicks = 0;
        this.mob.resetFallDistance(); // start the flight at 0, regardless of pre-jump state
        this.mob.getJumpControl().jump();
        this.jumpTriggered = true;
        return false;
    }

    private static boolean isJumpEdge(Path path, int index) {
        if (index <= 0 || index >= path.getNodeCount()) {
            return false;
        }
        Node from = path.getNode(index - 1);
        Node to = path.getNode(index);
        return Math.max(Math.abs(to.x - from.x), Math.abs(to.z - from.z)) >= 2;
    }

    /**
     * Simulates a normal mob jump's vertical arc tick-by-tick (see GRAVITY/VERTICAL_DRAG/
     * JUMP_INITIAL_VERTICAL_VELOCITY doc comments for where the constants come from) and
     * returns how many ticks it takes to first reach dropHeight blocks below the takeoff
     * height. dropHeight=0 (same-height landing) simulates to ~10 ticks, matching this file's
     * own long-documented "~10-11 tick full arc" - the model reproduces a figure this codebase
     * already arrived at empirically, not just a theoretical guess. A larger dropHeight
     * naturally takes more ticks (falling further takes longer), which is exactly why a
     * descending jump can't reuse the same-height required-speed figure without overshooting -
     * the same root mechanism as the earlier direction-dependent overshoot bug, just from a
     * genuine height difference this time instead of leftover approach momentum.
     */
    private static int simulateAirborneTicks(int dropHeight) {
        double y = 0.0;
        double vy = JUMP_INITIAL_VERTICAL_VELOCITY;
        int ticks = 0;
        int maxTicks = 100; // safety cap - should never be reached for any realistic dropHeight
        while (ticks < maxTicks) {
            ticks++;
            vy = (vy - GRAVITY) * VERTICAL_DRAG;
            y += vy;
            if (y <= -dropHeight) {
                return ticks;
            }
        }
        return maxTicks;
    }

    /**
     * Shows live jump-execution state as a floating nameplate above the mob, so the in-game
     * debug view (screenshots of the companion mid-course) carries this controller's state
     * alongside CompanionPathDebugPayload's node-graph overlay, not just the console log lines
     * above. Only active while /dropzone debugpath is on - never touches the name outside that,
     * and restores normal (invisible custom name) state the instant debug mode is toggled off.
     */
    private void setDebugStatus(@Nullable String text) {
        if (!DebugSettings.isPathDebugEnabled()) {
            if (this.mob.isCustomNameVisible()) {
                this.mob.setCustomNameVisible(false);
            }
            return;
        }
        if (text == null) {
            this.mob.setCustomNameVisible(false);
        } else {
            this.mob.setCustomName(Component.literal(text));
            this.mob.setCustomNameVisible(true);
        }
    }
}
