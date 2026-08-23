package com.dorosz.dropzone.ai.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * Swarm Kiting - Peter's own ask, sub-milestone 3/5 of the larger multi-mob combat AI overhaul
 * (follows CompanionThreatSensor, 2/5). While outnumbered by 3+ hostiles actively chasing THIS
 * companion (hostile.getTarget() == companion - real vanilla retaliation/alert-propagation
 * signal, driven entirely by the hostile's own HurtByTargetGoal(mob).setAlertOthers(...), not a
 * proximity guess: a mob only starts "chasing" once it's actually traded a hit and its alert
 * group has been notified, real vanilla horde-aggro behavior - confirmed directly against
 * Zombie.addBehaviourGoals() during planning), backs away from the primary target while facing
 * it, attacks whichever hostile is currently physically closest to the companion's own collision
 * box the instant it's in range and off cooldown, and steps back again during the ensuing swing
 * recharge.
 *
 * Deliberately melee-only (canWieldMelee(), mirroring CompanionMeleeAttackGoal's own gate
 * exactly) - a companion on CombatProfile.RANGED already has its own back-off-while-shooting
 * behavior via vanilla RangedBowAttackGoal's existing strafing, and this goal forcing melee
 * kiting onto it would contradict that profile's own "never melees" spec.
 *
 * No explicit CombatStance check needed - requires getTarget() != null, and only DEFENSIVE-and-
 * above stances ever populate a target at all (CompanionDefendOwnerGoal/CompanionAssistOwnerGoal/
 * CompanionSelfDefenseGoal are all gated at DEFENSIVE+; CompanionHuntHostilesGoal at AGGRESSIVE)
 * - one gate to keep in sync, not two, same reasoning CompanionMeleeAttackGoal/
 * CompanionRangedAttackGoal already rely on.
 *
 * Registered at priority 3 (see registerGoals()'s own comment for why the whole tier below it
 * shifted up by one to make room) - strictly below CompanionEmergencyRetreatGoal(2) so a health-
 * critical retreat can always preempt an active kiting loop, strictly above the attack goals
 * (now 4) so this goal can preempt THEM the instant a 3rd chaser appears. Claims Flag.MOVE,
 * Flag.LOOK - the same shape as the goals it needs to preempt.
 *
 * Calls companion.doHurtTarget(Entity) directly with an explicit, dynamically-retargeted nearest
 * hostile rather than mob.getTarget() - doHurtTarget() takes an explicit param specifically so
 * callers don't need to mutate the real target to hit something else - the primary target
 * (getTarget()) stays the facing/kiting anchor throughout, while the ACTUAL swing target can be
 * a different, closer hostile every single tick. "Aggression Trigger" (Peter's own term for the
 * exit condition) is purely this goal releasing MOVE/LOOK back to CompanionMeleeAttackGoal - it
 * never touches the player-selected CombatStance setting (confirmed directly with Peter).
 *
 * Back-away movement is MoveControl.strafe() (a raw movement-input pulse resolved against
 * whatever yaw lookAt() most recently set, never touching yaw itself - the real mechanism this
 * goal shipped with, confirmed by Peter to have the right speed/feel for kiting), with direction
 * chosen each tick by scoring a small set of candidate directions via a short lookahead
 * (openSpaceInDirection()) rather than committed real pathfinding - an earlier attempt to add
 * obstacle/ledge awareness via full PathNavigation.moveTo() pathfinding broke both facing
 * (vanilla's own MOVE_TO handling auto-rotates toward the walking direction, fighting lookAt())
 * and effective range (committing to a full search-radius destination walked the companion out
 * of melee reach) - reverted per Peter's own explicit ask to keep strafe() as the primary
 * mechanism. The lookahead is a second, later refinement on top of that revert (Peter: "avoid
 * backing up into dead ends or corners as best as it can") - it only ever picks which single
 * strafe() pulse to send this tick, never commits to a path, so it can't reintroduce either
 * regression. See openSpaceInDirection()'s own doc comment for exactly how.
 *
 * "Chasing" ALSO requires reachability, not just hostile.getTarget() == companion on its own -
 * real bug Peter reported: a walled-off arena (nothing can get in, companion can't get out) with
 * hostiles alerted onto the companion from outside it (same underlying alert-propagation
 * mechanism this goal's swarm detection already relies on - see this doc's own opening
 * paragraph) meant those hostiles stayed permanently "chasing" by that signal alone despite being
 * physically unable to ever close distance, so the swarm count could never drop to
 * SWARM_EXIT_COUNT and Kiting Mode ran forever against a threat that could never actually land a
 * hit. Same root shape as the target-selector reachability bug CompanionTargetReachabilityGoal
 * already fixes elsewhere (a "chasing"/"targeting" signal with no reachability awareness at all)
 * - and the same shared CompanionThreatSensor.canReachByMelee() check is reused here rather than
 * a third reimplementation, just applied from the opposite direction: that goal asks "can the
 * COMPANION reach ITS target," this one asks "could this HOSTILE ever actually reach the
 * COMPANION" - answered with the same companion-side pathfind as a practical proxy (a solid
 * wall/fence blocks travel symmetrically for similarly-sized ground mobs either way, which is
 * exactly the real-world case Peter hit) rather than running the hostile's own separate
 * navigation, which this goal has no direct access to drive. See refreshReachableChasers()'s own
 * doc comment for why this is cached/throttled rather than computed fresh every tick - and, once
 * shipped, for a second real bug ("kiting is broken," reachableChaserCount stuck at 0 against
 * genuinely reachable hostiles) the airborne-tick PathNavigation.createPath() quirk caused here
 * too, and how that got fixed.
 */
public class CompanionKitingGoal extends Goal {
    private static final int SWARM_ENTER_COUNT = 3;
    private static final int SWARM_EXIT_COUNT = 2;
    /** Same distance CompanionThreatSensor already uses to classify a melee threat as currently
     *  relevant (see that constant's own doc comment - proven across a full session of live
     *  multi-zombie testing) - reused rather than inventing a second "how close counts as
     *  swarming me" number that could silently drift out of sync with it. */
    private static final double SWARM_SCAN_RADIUS = CompanionThreatSensor.MELEE_THREAT_RADIUS;
    /** Real regression Peter reported after a first attempt at "smarter pathfinding" replaced
     *  this goal's original MoveControl.strafe()-based back-away with real PathNavigation.moveTo()
     *  pathfinding: the companion stopped facing its primary threat (vanilla's own MOVE_TO
     *  handling auto-rotates the mob to face its OWN walking direction, fighting this goal's
     *  lookAt() call - strafe() never has this problem, since it's resolved against whatever yaw
     *  lookAt() already set, never touches yaw itself) and walked too far to actually land a hit
     *  (committing to a full search-radius destination rather than a tight, continuous nudge).
     *  Reverted to strafe() as the primary mechanism per Peter's own explicit ask ("have what we
     *  had before") - see openSpaceInDirection()'s own doc comment for how obstacle/ledge/corner
     *  awareness was added back WITHOUT reintroducing either regression. */
    private static final float STRAFE_BACKWARD = -0.5F;
    /** Magnitude for the diagonal/lateral candidate directions in RETREAT_DIRECTIONS - same
     *  magnitude as STRAFE_BACKWARD for a natural-feeling sidestep, not an arbitrary second
     *  number. */
    private static final float STRAFE_SIDE = 0.5F;
    /** How many blocks ahead openSpaceInDirection() checks when scoring a candidate retreat
     *  direction - Peter's own ask ("avoid backing up into dead ends or corners as best as it
     *  can"). 3 is deliberately short: long enough to notice "this direction pinches into a
     *  corner right around here" (the actual reported problem), short enough that the scoring
     *  stays a genuinely per-tick, re-evaluated-fresh decision rather than something that reads
     *  like real path planning - matches this goal's whole "lookahead only chooses direction, one
     *  strafe() pulse commits to it" design (see the tick()-loop comment for why that distinction
     *  is what keeps facing/range from regressing again). */
    private static final int LOOKAHEAD_STEPS = 3;
    /** Every LOCAL (forward, strafe) direction openSpaceInDirection() scores each tick, in
     *  priority order for tie-breaking (straight back listed first: real vanilla kiting/backing-
     *  away feel should still prefer moving directly away from the primary threat whenever
     *  nothing about the terrain says otherwise, matching the original strafe()-only behavior
     *  Peter confirmed felt right). The two diagonals were already tried by the original
     *  single-step check; the two pure-lateral directions are new here - a dead end can pinch in
     *  such a way that neither straight-back nor a diagonal has 3 clear steps but a pure sidestep
     *  does, and scoring only needs one more cheap direction to catch that case. */
    private static final float[][] RETREAT_DIRECTIONS = {
            {STRAFE_BACKWARD, 0.0F},
            {STRAFE_BACKWARD, STRAFE_SIDE},
            {STRAFE_BACKWARD, -STRAFE_SIDE},
            {0.0F, STRAFE_SIDE},
            {0.0F, -STRAFE_SIDE},
    };
    private static final float LOOK_MAX_YAW = 30.0F;
    private static final float LOOK_MAX_PITCH = 30.0F;
    /** How often refreshReachableChasers() re-runs its per-candidate reachability pathfind scan -
     *  same 10-tick idiom real vanilla TargetGoal.reachCache uses internally for its own
     *  per-target reachability cache (verified against decompiled source while building
     *  CompanionTargetReachabilityGoal) - a real pathfind per nearby hostile every single tick
     *  (this goal's own tick() already runs every tick via requiresUpdateEveryTick()) would be a
     *  genuine per-tick cost this codebase has never paid anywhere else; a hostile's reachability
     *  through a wall doesn't change tick-to-tick, so a short cache is free correctness, not a
     *  meaningfully stale one. */
    private static final long REACHABILITY_REFRESH_TICKS = 10L;
    /** Hard cap on how many real CompanionThreatSensor.canReachByMelee() checks
     *  refreshReachableChasers() will run in a single pass - defense-in-depth on top of that
     *  method's own line-of-sight pre-filter (see its doc comment for the real lag spike Peter
     *  reported that both of these exist to fix: a large horde alerted onto the companion from
     *  outside a walled arena, each one paying the expensive worst-case cost of a real, doomed-to-
     *  fail A* search, every refresh). The LOS filter alone handles the reported case (a solid
     *  wall blocks sight and pathing together), but doesn't bound a hypothetical open-sightline-
     *  but-genuinely-unreachable case (e.g. across a canyon or lava moat, both real terrain this
     *  companion's own test arena has) - this caps the absolute worst case regardless. Candidates
     *  are checked nearest-first (see the sort in refreshReachableChasers()) so a capped scan
     *  still prioritizes exactly the hostiles most likely to matter for the swarm-count/nearest-
     *  chaser decision; anything past the cap is simply picked up again on the NEXT refresh
     *  (REACHABILITY_REFRESH_TICKS later), not lost. */
    private static final int MAX_REACHABILITY_CHECKS_PER_REFRESH = 8;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    // Real bug: this used to be initialized to Long.MIN_VALUE (intending "definitely due for a
    // refresh on the very first check") - but `time - Long.MIN_VALUE` (time is a small positive
    // game tick count) silently OVERFLOWS long arithmetic and wraps around to a huge NEGATIVE
    // number, which is always < REACHABILITY_REFRESH_TICKS - meaning refreshReachableChasers()
    // returned on its very first line, forever, on EVERY call, and never once reached the line
    // that would have updated this field away from Long.MIN_VALUE. cachedChaserCount/
    // cachedNearestChaser stayed stuck at their Java default values (0/null) permanently - the
    // real explanation for "kiting is broken" (reachableChaserCount=0 unconditionally, even
    // against zombies standing right next to the companion) once Peter retested and it STILL
    // showed 0 after the separate, real airborne-tick fix above (that fix was legitimate for
    // CompanionTargetReachabilityGoal, whose own `lastCheck` field defaults to plain 0 with no
    // such overflow risk - but did nothing for this class's own, different bug). Fixed simply by
    // defaulting to 0, same as every other throttle timestamp field in this codebase
    // (CompanionWeaponSelectionGoal.lastCheck, CompanionTargetReachabilityGoal.lastCheck) - the
    // first refresh just happens within the first REACHABILITY_REFRESH_TICKS of the world/entity
    // existing, exactly as those two already do, no special sentinel needed at all.
    private long lastReachabilityRefresh;
    private int cachedChaserCount;
    @Nullable
    private Monster cachedNearestChaser;

    public CompanionKitingGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.companion.getTarget() == null || !this.canWieldMelee()) {
            return false;
        }
        int chaserCount = this.countChasers();
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] kiting canUse: reachableChaserCount={} primary={}",
                    chaserCount, this.companion.getTarget()
            );
        }
        return chaserCount >= SWARM_ENTER_COUNT;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.companion.getTarget() == null || !this.canWieldMelee()) {
            return false;
        }
        // "Drops to 2 or fewer" read literally: for an integer count, "count > SWARM_EXIT_COUNT"
        // and "count >= SWARM_ENTER_COUNT" are the exact same boundary (both trip at 3) - kept as
        // two named constants anyway, not one, so this reads as "continues until it drops to 2 or
        // fewer" the way Peter's own spec is worded, not as an unexplained >=3 restated twice.
        // GoalSelector never asks canUse() and canContinueToUse() for the same goal on the same
        // tick (verified against real source) - a running goal only ever gets this method, a
        // non-running one only ever gets canUse() - so there's no gap between the two thresholds
        // for flicker to hide in; the only real instability source is the underlying chaser count
        // itself changing (a kill, a new alert), which is genuine state change, not noise.
        return this.countChasers() > SWARM_EXIT_COUNT;
    }

    @Override
    public void start() {
        this.companion.setAggressive(true);
        // Clear whatever path CompanionMeleeAttackGoal (or whichever goal Kiting just preempted)
        // had queued up toward the target - tick()'s own per-tick getNavigation().stop() (right
        // before each strafe) already covers every subsequent tick, but start() runs before
        // tick() ever does, so this is the one-time initial clear.
        this.companion.getNavigation().stop();
    }

    @Override
    public void stop() {
        this.companion.setAggressive(false);
        this.companion.getNavigation().stop();
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone] kiting: exiting (chaserCount={})", this.countChasers());
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity primaryThreat = this.companion.getTarget();
        if (primaryThreat == null) {
            return;
        }
        this.companion.lookAt(primaryThreat, LOOK_MAX_YAW, LOOK_MAX_PITCH);

        Monster nearest = this.findNearestChaser();
        if (nearest != null
                && this.companion.isWithinMeleeAttackRange(nearest)
                && this.companion.getSensing().hasLineOfSight(nearest)
                && this.companion.isAttackReady()) {
            this.companion.swing(InteractionHand.MAIN_HAND);
            this.companion.doHurtTarget(nearest);
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] kiting attack: target={} primary={}", nearest, primaryThreat);
            }
        }

        // Real vanilla RangedBowAttackGoal.tick() (verified during planning) calls
        // getNavigation().stop() immediately before every strafing tick, specifically so a
        // leftover path from whatever goal it just interrupted can't fight the strafe input on
        // the same tick. This goal preempts CompanionMeleeAttackGoal, which may well have an
        // active moveTo()-driven path toward the target queued up at the exact moment Kiting
        // takes over - mirrored here for the same reason, every tick, not just once in start().
        this.companion.getNavigation().stop();
        // Score every candidate retreat direction by how much genuinely open space lies ahead
        // (see openSpaceInDirection()'s own doc comment) and take whichever scores best -
        // Peter's own ask: the single-step-only check alone only ever noticed a dead end once
        // already standing right at its edge; this recognizes "backing straight up leads into a
        // corner two steps from now" and prefers a more open direction instead, before getting
        // wedged in. Still exactly one strafe() pulse per tick either way - the lookahead is
        // purely for SCORING which direction to take right now, never a commitment to a multi-
        // step path, so facing/effective range stay exactly as they were once movement reverted
        // to strafe() (see STRAFE_BACKWARD's own doc comment for that whole story).
        float bestForward = 0.0F;
        float bestStrafe = 0.0F;
        int bestOpenSteps = 0;
        for (float[] direction : RETREAT_DIRECTIONS) {
            int openSteps = this.openSpaceInDirection(direction[0], direction[1]);
            if (openSteps > bestOpenSteps) {
                bestOpenSteps = openSteps;
                bestForward = direction[0];
                bestStrafe = direction[1];
            }
        }
        if (bestOpenSteps > 0) {
            this.companion.getMoveControl().strafe(bestForward, bestStrafe);
        }
        // else: every candidate direction is a dead end within LOOKAHEAD_STEPS - stand still,
        // the attack check above still keeps landing hits stationary, the safest possible
        // default when there's genuinely nowhere good to go.
    }

    /** World-space (dx, dz) unit offset for a given LOCAL (forward, strafe) movement input,
     *  using the exact real vanilla yaw-rotation formula MoveControl.tick()'s own STRAFE branch
     *  uses internally to resolve strafe()'s inputs against the mob's current facing (verified
     *  against decompiled source, not guessed) - forward=STRAFE_BACKWARD is directly backward,
     *  matching strafe()'s own convention; strafe=+/-STRAFE_SIDE is sideways. */
    private Vec3 localToWorldOffset(float forward, float strafe) {
        float yawRad = this.companion.getYRot() * ((float) Math.PI / 180.0F);
        float sin = Mth.sin(yawRad);
        float cos = Mth.cos(yawRad);
        return new Vec3(forward * cos - strafe * sin, 0.0D, strafe * cos + forward * sin);
    }

    /** How many consecutive walkable steps (up to LOOKAHEAD_STEPS) exist in the given LOCAL
     *  direction - Peter's own ask ("kiting to avoid backing up into dead ends or corners as
     *  best as it can"). Used purely to SCORE candidate retreat directions against each other
     *  (more open space ahead = better) - NOT to plan or commit to a multi-step path; the
     *  companion still only ever takes one strafe() pulse per tick, toward whichever direction
     *  currently scores best, re-evaluated completely fresh next tick. This is the real
     *  difference from a committed pathfind (the earlier, reverted approach that broke facing/
     *  range): a lookahead used only for choosing direction can't accidentally walk the
     *  companion anywhere on its own. Replicates the exact real per-block check vanilla's own
     *  MoveControl.isWalkable() performs internally (verified against decompiled source, not
     *  guessed - see localToWorldOffset()'s own doc comment for the shared trig), applied at each
     *  successive distance along the direction rather than just the very first block. Unlike
     *  vanilla's own isWalkable(), a zero-open-steps result is never papered over with a forced-
     *  forward fallback (vanilla's real fallback, verified in the same method) - see tick()'s own
     *  comment for why standing still is the correct fallback here instead. */
    private int openSpaceInDirection(float forward, float strafe) {
        NodeEvaluator nodeEvaluator = this.companion.getNavigation().getNodeEvaluator();
        if (nodeEvaluator == null) {
            // No evaluator to check against at all - treat as fully open rather than refusing to
            // move, matching the same null-safety default the original single-step check used.
            return LOOKAHEAD_STEPS;
        }
        Vec3 direction = this.localToWorldOffset(forward, strafe).normalize();
        int openSteps = 0;
        for (int step = 1; step <= LOOKAHEAD_STEPS; step++) {
            Vec3 offset = direction.scale(step);
            BlockPos target = BlockPos.containing(
                    this.companion.getX() + offset.x, this.companion.getBlockY(), this.companion.getZ() + offset.z
            );
            if (nodeEvaluator.getPathType(this.companion, target) != PathType.WALKABLE) {
                break;
            }
            openSteps++;
        }
        return openSteps;
    }

    /** Nearest currently-chasing, REACHABLE hostile to the companion's own collision box,
     *  independent of getTarget() - the dynamic per-tick retarget
     *  CompanionEntity.doHurtTarget(Entity) is built to take an explicit target for. Backed by
     *  the same cached scan countChasers() uses (see refreshReachableChasers()'s own doc comment)
     *  - not just for the shared pathfind cost, but for correctness too: without the reachability
     *  filter, a hostile standing right against the FAR side of a thin wall could easily be the
     *  geometrically nearest entity by raw distance while never actually reachable, permanently
     *  shadowing a farther-but-real chaser inside the arena out of ever being picked here even
     *  once IT enters real attack range. Null if nothing currently qualifies (canUse()/
     *  canContinueToUse() require SWARM_ENTER_COUNT/SWARM_EXIT_COUNT reachable chasers to even be
     *  running, so this is only null if the swarm has evaporated since the last cache refresh). */
    @Nullable
    private Monster findNearestChaser() {
        this.refreshReachableChasers();
        return this.cachedNearestChaser;
    }

    private int countChasers() {
        this.refreshReachableChasers();
        return this.cachedChaserCount;
    }

    /** Recomputes cachedChaserCount/cachedNearestChaser from a fresh scan, throttled to once per
     *  REACHABILITY_REFRESH_TICKS (see that constant's own doc comment for why this can't just
     *  run every tick) - both callers (countChasers()/findNearestChaser()) share one scan and one
     *  cache rather than each throttling separately, so a single tick's worth of goal logic
     *  (canContinueToUse() then tick()) always sees a mutually-consistent reading, never a chaser
     *  count from one refresh paired with a "nearest" from a slightly different one. A hostile
     *  only counts as a real chaser here if BOTH hostile.getTarget() == companion (the existing
     *  real vanilla alert-propagation "chasing" signal) AND
     *  CompanionThreatSensor.canReachByMelee(hostile) (the new check - Peter's own reported bug:
     *  hostiles alerted onto the companion from outside a walled arena stayed "chasing" forever
     *  by the first signal alone despite genuinely never being able to close distance). */
    private void refreshReachableChasers() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastReachabilityRefresh < REACHABILITY_REFRESH_TICKS) {
            return;
        }
        // Real regression Peter reported ("kiting is broken") immediately after this filter was
        // added: root-caused to CompanionThreatSensor.canCheckReachabilityNow()'s own airborne-
        // tick quirk (see that method's own doc comment for the full story) - during active
        // kiting/combat the companion can be off-ground often enough that landing this scan on an
        // airborne tick isn't rare, and every candidate's pathfind would silently and wrongly come
        // back "unreachable" that whole refresh. Deliberately NOT advancing lastReachabilityRefresh
        // here - retrying again next tick (cheap: just an onGround()-style check, no pathfind)
        // rather than losing a full REACHABILITY_REFRESH_TICKS window to a doomed scan, and
        // deliberately leaving the existing cache untouched rather than guessing in either
        // direction while we can't get a trustworthy reading.
        if (!this.threatSensor.canCheckReachabilityNow()) {
            return;
        }
        this.lastReachabilityRefresh = time;

        // Nearest-first, capped at MAX_REACHABILITY_CHECKS_PER_REFRESH (see that constant's own
        // doc comment) - filter to "chasing" first (free, no pathfind), sort what's left by
        // distance, then only spend real canReachByMelee() checks (LOS-filtered internally, but
        // still a real pathfind for anything with sight) on the closest few, exactly the ones
        // most relevant to the swarm-count/nearest-chaser decision anyway.
        List<CompanionThreatSensor.ThreatReading> chasing = new ArrayList<>();
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(SWARM_SCAN_RADIUS)) {
            if (reading.hostile().getTarget() == this.companion) {
                chasing.add(reading);
            }
        }
        chasing.sort(Comparator.comparingDouble(CompanionThreatSensor.ThreatReading::distanceSqr));

        int count = 0;
        Monster nearest = null;
        double nearestDistanceSqr = Double.MAX_VALUE;
        int checked = 0;
        for (CompanionThreatSensor.ThreatReading reading : chasing) {
            if (checked >= MAX_REACHABILITY_CHECKS_PER_REFRESH) {
                break;
            }
            checked++;
            if (!this.threatSensor.canReachByMelee(reading.hostile())) {
                continue;
            }
            count++;
            if (reading.distanceSqr() < nearestDistanceSqr) {
                nearestDistanceSqr = reading.distanceSqr();
                nearest = reading.hostile();
            }
        }
        this.cachedChaserCount = count;
        this.cachedNearestChaser = nearest;
    }

    /** Mirrors CompanionMeleeAttackGoal's own canWieldMelee() exactly - Kiting Mode is explicitly
     *  a melee behavior and must never activate for a companion currently using a bow
     *  (CombatProfile.RANGED already has its own kiting-equivalent via vanilla
     *  RangedBowAttackGoal's own strafing). */
    private boolean canWieldMelee() {
        return this.companion.getProfile() != CombatProfile.RANGED
                && !CompanionEntity.isRangedWeapon(this.companion.getItemBySlot(EquipmentSlot.MAINHAND));
    }
}
