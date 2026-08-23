package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.Vec3;

/**
 * Tactical Retreat &amp; Reset - Peter's own ask, sub-milestone 1/5 of the larger multi-mob
 * combat AI overhaul: if the companion is fighting multiple hostiles and drops below 20% max
 * health, flee a real distance, consume a healing item, then immediately resume the same fight.
 *
 * Deliberately NEVER calls setTarget(null) or otherwise touches the companion's target - worked
 * out during planning that this matters, not just a stylistic choice: three of the four
 * target-selector goals (CompanionAssistOwnerGoal/CompanionDefendOwnerGoal/
 * CompanionSelfDefenseGoal) are edge-triggered on an owner/self hurt-event timestamp that's
 * already been consumed the moment they first acquired the CURRENT fight - clearing the target
 * and hoping one of them "naturally" re-fires for that same fight would frequently just never
 * happen under REACTIVE (the documented default stance), since retreating safely means no NEW
 * hurt event occurs to re-trigger them. Instead, this goal claims Goal.Flag.MOVE (real vanilla
 * PanicGoal precedent - same flag, same "claim MOVE to force a flee" shape) at a lower priority
 * number than the attack goals. CompanionMeleeAttackGoal/CompanionRangedAttackGoal key off
 * getTarget() directly with no timestamp gating at all, so claiming MOVE alone is enough to
 * force them to stop (GoalSelector's own flag-preemption mechanic) - and the instant this
 * goal's own canContinueToUse() goes false, MOVE releases and they resume in the very same
 * tick, target still intact the whole time. "Immediately turn back around to re-engage" falls
 * out for free this way, with zero target-selector changes needed.
 *
 * "Where is danger" (the flee direction/destination) and "how many hostiles" (the outnumbered
 * check below) are now answered by CompanionThreatSensor (sub-milestone 2/5, following directly
 * after this one) - see that class's own doc comment for the reasoning behind its wider ranged-
 * threat radius and real scored-candidate escape search, both of which replaced ad-hoc logic that
 * used to live directly in this file.
 */
public class CompanionEmergencyRetreatGoal extends Goal {
    /** Raised from the original 0.2F (20%) after a real data point from Peter's own testing: in a
     *  sustained multi-zombie fight, the debug log showed health hovering between roughly 4 and
     *  13 (out of 20) for a full 90+ seconds, with the LOWEST point reached across the entire log
     *  being 4.07 - just barely above the old 20% (4.0) cutoff - and it never once dropped below
     *  that. `emergencyRetreat check` (this goal's own canUse() debug line, logged right after the
     *  health gate) appeared ZERO times in that whole log - the goal's health check never once let
     *  it even evaluate further. Not a logic bug in the trigger itself: the slow trickle of
     *  passive well-fed regen plus brief target-null gaps between individual zombie engagements
     *  kept pulling health back up just enough to dodge the threshold, over and over, without ever
     *  actually stabilizing the companion - it was in real sustained danger the whole fight, but
     *  the safety valve never opened. 0.35F (35%) gives genuine margin to actually trigger during
     *  a fight like that instead of requiring a razor's-edge dip a fluctuating fight can
     *  perpetually skirt without ever crossing. */
    private static final float HEALTH_THRESHOLD_FRACTION = 0.35F;
    private static final double THREAT_SCAN_RADIUS = 10.0D;
    private static final int MIN_HOSTILE_COUNT = 2;
    /** Real vanilla DefaultRandomPos.getPosAway() search bounds - generous enough to actually
     *  put distance between the companion and the threat, not so wide it wanders unreasonably
     *  far from the fight it's about to return to. */
    private static final int FLEE_SEARCH_RADIUS = 16;
    private static final int FLEE_SEARCH_VERTICAL = 8;
    private static final double FLEE_SPEED_MODIFIER = 1.2D;
    /** Real bug Peter reported: "normally the players walk at a slower pace when they consume an
     *  item... this one they just stop... let the zombies hit them... constantly heal over and
     *  over again." Real vanilla players genuinely CAN keep walking (just slower) while eating/
     *  drinking/blocking - `isUsingItem()` doesn't freeze movement, it only factors into a speed
     *  reduction. This goal's own healing phase never issued any movement at all once it reached
     *  its first flee spot - CompanionHealingConsumption only manages the item state machine, it
     *  never drives navigation, so with nothing else telling it to move, the companion just
     *  planted in place for the whole ~1.5s bite, an easy stationary target that could (and did)
     *  get caught and re-triggered into another identical cycle. Reduced from FLEE_SPEED_MODIFIER
     *  to mirror the real "slower while consuming" feel rather than fleeing at full pace mid-bite. */
    private static final double HEAL_RETREAT_SPEED_MODIFIER = 0.6D;

    private final CompanionEntity companion;
    private final CompanionHealingConsumption consumption;
    private final CompanionThreatSensor threatSensor;
    /** True once the healing phase has been started (CompanionHealingConsumption.tryStart()
     *  called) for this activation - separate from consumption.isActive(), since tryStart()
     *  can return immediately with nothing to do (empty hotbar) and the goal still needs to
     *  know "already tried" so it releases control rather than retrying forever. */
    private boolean healStarted;
    /** True once a flee attempt has actually gotten the companion moving (PathNavigation.moveTo()
     *  returned true - a real path was found). Real bug Peter reported ("jungled and trashed" by
     *  8 zombies) and root-caused directly in the debug log: a flee target 14.45 blocks away was
     *  computed correctly, then "navigation done, starting heal" logged on the SAME timestamp with
     *  zero travel in between - the companion just started eating exactly where it stood,
     *  surrounded. Same underlying vanilla quirk already found once before for weapon-selection
     *  reachability: PathNavigation.createPath() silently bails to a null path (reported as "done"
     *  immediately, nothing ever moving) if the mob isn't onGround() at that exact tick - very
     *  plausible right when this goal starts, since it only ever starts while already under
     *  attack. Without tracking whether a real move ever actually began, a single bad-luck
     *  airborne tick silently turned "flee" into "heal immediately in place," which is about the
     *  worst possible outcome against a real horde. */
    private boolean fleeMoveSucceeded;
    /** True once this activation has given up trying to reach a flee destination - for any of
     *  three distinct reasons: (1) there's genuinely nowhere to flee to at all (no threat, or the
     *  sensor's own scored search found no viable spot - a real "surrounded with no way out"
     *  case, set in attemptFlee()); (2) MAX_FLEE_ATTEMPTS of retrying a plausible one-tick
     *  airborne failure were exhausted (also attemptFlee()); or (3) a real move genuinely started
     *  but then stalled out mid-journey without ever completing (set in tick()'s own stuck check -
     *  see STUCK_CHECK_INTERVAL_TICKS's own doc comment). Distinct from fleeMoveSucceeded
     *  specifically so tick() can tell "give up and heal right here" apart from "keep retrying" -
     *  without it, any of these three cases would either retry forever or wait out a real
     *  movement that was never actually going to complete, both worse than healing wherever the
     *  companion currently stands. */
    private boolean fleeAbandoned;
    /** Bounds the retry loop for the transient-airborne-failure case (a real destination exists,
     *  moveTo() just hasn't succeeded yet) - generous enough (1 real second) to ride out a brief
     *  mid-knockback moment, but bounded so an unexpected edge case still falls through to healing
     *  in place rather than doing nothing at all indefinitely. */
    private static final int MAX_FLEE_ATTEMPTS = 20;
    private int fleeAttemptTicks;
    /** Real bug Peter reported ("everything was looking good up until the end") - traced via the
     *  debug log to a real fifth failure mode in this goal, distinct from the four already fixed:
     *  a flee attempt against 10 threats (relevantThreats=10, bestMinDistance=0.47 - genuinely
     *  boxed in) succeeded at STARTING (moveStarted=true), then simply never completed - no
     *  further emergencyRetreat/threatSensor/healing log lines appeared for the entire rest of a
     *  12+ second death spiral. Verified against real decompiled source why: vanilla's own
     *  PathNavigation.doStuckDetection() only checks every 100 ticks (5 real seconds), and only
     *  gives up if the mob moved almost nothing in that whole window - at ~3 damage every half
     *  second from a packed mob crowd, the companion doesn't have anywhere near 5 seconds to
     *  spare, and evidently made just enough tiny, jostled progress to dodge vanilla's own
     *  threshold without ever actually completing the path (very plausible when physically wedged
     *  against a crowd of other entities, not a terrain obstruction vanilla's pathfinder would
     *  route around). This goal needs its own much faster, much stricter progress check - it
     *  can't afford to wait out vanilla's own timeout. */
    private static final int STUCK_CHECK_INTERVAL_TICKS = 10;
    /** 0.5 blocks, squared. Real forward movement over half a second at any of this goal's own
     *  speed modifiers clears this easily under normal conditions - anything less means genuinely
     *  jammed, not just briefly jostled by a nearby hit or minor pathing wobble. */
    private static final double STUCK_MIN_PROGRESS_SQR = 0.25D;
    private long lastStuckCheckTick;
    private Vec3 lastStuckCheckPos;
    /** Matches CompanionActiveDefenseGoal.SCAN_RADIUS's own reasoning exactly - every candidate
     *  tickLastStandDefense() considers must already be within real melee attack range to matter
     *  at all, so a small scan box keeps this cheap enough to run unthrottled, every tick, for
     *  the entire time the companion is genuinely trapped. */
    private static final double LAST_STAND_SCAN_RADIUS = 6.0D;

    public CompanionEmergencyRetreatGoal(CompanionEntity companion) {
        this.companion = companion;
        this.consumption = new CompanionHealingConsumption(companion);
        this.threatSensor = new CompanionThreatSensor(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.companion.getHealth() >= this.companion.getMaxHealth() * HEALTH_THRESHOLD_FRACTION) {
            return false;
        }
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] emergencyRetreat check: health={}/{} target={} nearbyHostiles={}",
                    this.companion.getHealth(), this.companion.getMaxHealth(),
                    this.companion.getTarget(), this.countNearbyHostiles()
            );
        }
        // Peter's own ask: don't flee just because hostiles happen to be physically nearby - only
        // when the companion actually knows it's in a fight. getTarget() is the right signal for
        // that rather than inventing a new one: it's the same field every target-selector goal
        // (CompanionDefendOwnerGoal/CompanionAssistOwnerGoal/CompanionSelfDefenseGoal, the last of
        // which wraps vanilla's own real HurtByTargetGoal) already populates the instant the
        // companion is hurt or picks a fight, under whatever CombatStance is active - reusing it
        // means "aware of danger" tracks the same logic already governing when it fights at all,
        // not a second parallel definition of "danger" to keep in sync. A companion that's simply
        // standing near an unaware mob (behind glass, asleep, engaged with something else
        // entirely) has no target and now correctly won't panic-flee for it. The nearby-hostile
        // COUNT check below is unchanged and still answers a different question once aggro is
        // confirmed real: not "is there danger" but "am I specifically outnumbered enough that
        // fleeing beats just fighting it out".
        if (this.companion.getTarget() == null) {
            return false;
        }
        return this.countNearbyHostiles() >= MIN_HOSTILE_COUNT;
    }

    @Override
    public void start() {
        this.healStarted = false;
        this.fleeMoveSucceeded = false;
        this.fleeAbandoned = false;
        this.fleeAttemptTicks = 0;
        this.attemptFlee();
    }

    /** Computes a fresh flee-away target and tries to actually start moving toward it - pulled
     *  out of start() so tick() can retry it on subsequent ticks if the very first attempt fails
     *  to get the companion moving at all (see fleeMoveSucceeded's own doc comment for why that
     *  can happen and why it matters). Sets fleeMoveSucceeded on success. On failure, sets
     *  fleeAbandoned instead of leaving the goal to retry forever if there's genuinely no
     *  destination to retry toward (no threat, or no viable escape spot at all) or if
     *  MAX_FLEE_ATTEMPTS of a plausible transient failure have been exhausted; otherwise leaves
     *  both false so tick() tries again next tick. */
    private void attemptFlee() {
        Vec3 fleeTarget = this.threatSensor.findEscapeDestination(FLEE_SEARCH_RADIUS, FLEE_SEARCH_VERTICAL);
        if (fleeTarget == null) {
            // Genuinely nothing to flee toward (no relevant threat at all, or the sensor's own
            // scored candidate search found no viable spot - a real "surrounded with no way out"
            // case) - not a transient failure worth retrying, just give up and heal wherever we
            // are. threatSensor's own findEscapeDestination() debug log already covers WHY (threat
            // count/split, centroid, attempts tried) - no need to duplicate that here.
            this.markTrapped();
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] emergencyRetreat attemptFlee: fleeTarget=null - no viable escape, healing in place");
            }
            return;
        }
        boolean moveStarted = this.companion.getNavigation().moveTo(fleeTarget.x, fleeTarget.y, fleeTarget.z, FLEE_SPEED_MODIFIER);
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] emergencyRetreat attemptFlee: fleeTarget={} moveStarted={} attempt={} distanceToFleeTarget={}",
                    fleeTarget, moveStarted, this.fleeAttemptTicks,
                    Math.sqrt(this.companion.position().distanceToSqr(fleeTarget))
            );
        }
        if (moveStarted) {
            this.fleeMoveSucceeded = true;
            this.lastStuckCheckTick = this.companion.level().getGameTime();
            this.lastStuckCheckPos = this.companion.position();
            // Real bug Peter reported: "the companion wouldn't run far away enough... normal ran
            // instead of sprinted" while zombies kept pace and kept landing hits. FLEE_SPEED_MODIFIER
            // alone was never going to fix that - it's just a PathNavigation-level multiplier fed
            // into the move-control layer, not the real vanilla sprint mechanic. Learned this exact
            // distinction the hard way during the M2 parkour work: setSprinting(true) adds a genuine
            // +30% ADD_MULTIPLIED_TOTAL MOVEMENT_SPEED attribute modifier (confirmed generic to any
            // LivingEntity, not player-only, via decompiled source back then) - a meaningfully bigger
            // and more reliable boost than tuning the path multiplier further. A companion that's
            // supposed to be fleeing for its life should look and move like it, not just plod along
            // slightly faster than usual.
            this.companion.setSprinting(true);
        } else {
            this.fleeAttemptTicks++;
            if (this.fleeAttemptTicks >= MAX_FLEE_ATTEMPTS) {
                // Exhausted the retry window - fall through to healing in place rather than doing
                // nothing at all indefinitely, matching the same fallback as the no-destination
                // case above.
                this.markTrapped();
            }
        }
    }

    @Override
    public void tick() {
        // Runs every tick for as long as fleeAbandoned is true, regardless of which branch below
        // is currently executing - see the method's own doc comment for why this needs to be
        // checked first, unconditionally, rather than folded into either branch.
        if (this.fleeAbandoned) {
            this.tickLastStandDefense();
        }
        if (!this.healStarted) {
            if (!this.fleeMoveSucceeded && !this.fleeAbandoned) {
                // Retry every tick until a real move actually starts (or gets abandoned), rather
                // than trusting isDone() (which reports "done" even for a flee that never
                // actually began) - see fleeMoveSucceeded's own doc comment for the real death
                // this prevents.
                this.attemptFlee();
                return;
            }
            if (this.fleeMoveSucceeded && !this.fleeAbandoned && !this.companion.getNavigation().isDone()) {
                // Real bug Peter reported ("everything was looking good up until the end") - see
                // STUCK_CHECK_INTERVAL_TICKS's own doc comment: vanilla's own stuck detection is
                // far too slow (5 real seconds) for a companion that can die well within that
                // window. Checked on our own, much shorter interval instead - if genuine forward
                // progress hasn't happened, give up on this specific destination and heal wherever
                // we currently are, reusing the exact same fleeAbandoned fallback already proven
                // safe for the "no viable destination at all" case.
                long time = this.companion.level().getGameTime();
                if (time - this.lastStuckCheckTick >= STUCK_CHECK_INTERVAL_TICKS) {
                    Vec3 currentPos = this.companion.position();
                    if (currentPos.distanceToSqr(this.lastStuckCheckPos) < STUCK_MIN_PROGRESS_SQR) {
                        this.markTrapped();
                        if (DebugSettings.isCombatDebugEnabled()) {
                            Dropzone.LOGGER.info(
                                    "[dropzone] emergencyRetreat: stuck mid-flee (moved less than {} blocks in {} ticks) - abandoning, healing in place",
                                    Math.sqrt(STUCK_MIN_PROGRESS_SQR), STUCK_CHECK_INTERVAL_TICKS
                            );
                        }
                    }
                    this.lastStuckCheckTick = time;
                    this.lastStuckCheckPos = currentPos;
                }
            }
            if (this.fleeAbandoned || this.companion.getNavigation().isDone()) {
                // Sprinting was only ever needed to outrun pursuers during the flee itself - stop
                // the instant real movement is done, same moment the healing phase takes over.
                this.companion.setSprinting(false);
                if (DebugSettings.isCombatDebugEnabled()) {
                    Dropzone.LOGGER.info(
                            "[dropzone] emergencyRetreat: navigation done, starting heal (health={}/{}, stillHaveTarget={})",
                            this.companion.getHealth(), this.companion.getMaxHealth(), this.companion.getTarget() != null
                    );
                }
                this.consumption.tryStart();
                this.healStarted = true;
            }
        } else {
            this.consumption.tick();
            // Keep gaining ground at a reduced ("eating") pace for as long as the bite is still
            // in progress, instead of planting in place the whole time - see
            // HEAL_RETREAT_SPEED_MODIFIER's own doc comment for the real bug this fixes. Only
            // issues a fresh move once the current leg is actually done (not every tick) so this
            // doesn't fight the navigation with a constantly-changing destination; each leg
            // re-reads the threat centroid, so a pursuer that's closed in gets accounted for on
            // the next leg rather than the goal blindly walking a stale, already-good-enough path.
            if (this.consumption.isActive() && this.companion.getNavigation().isDone()) {
                Vec3 fleeTarget = this.threatSensor.findEscapeDestination(FLEE_SEARCH_RADIUS, FLEE_SEARCH_VERTICAL);
                if (fleeTarget != null) {
                    this.companion.getNavigation().moveTo(fleeTarget.x, fleeTarget.y, fleeTarget.z, HEAL_RETREAT_SPEED_MODIFIER);
                }
            }
        }
    }

    @Override
    public boolean canContinueToUse() {
        // Commits to completing the flee-then-heal cycle once started, the same way vanilla's
        // own PanicGoal doesn't re-check its original trigger mid-flee either - simpler and
        // more predictable than re-evaluating health/hostile-count every tick while fleeing.
        // Once the healing phase has started, keep going only while CompanionHealingConsumption
        // is still actively mid-process - it may finish instantly (nothing found to consume) or
        // take several real ticks (the real eat/drink/throw animation), either way this
        // releases MOVE the moment it's done.
        return !this.healStarted || this.consumption.isActive();
    }

    @Override
    public void stop() {
        // Cleans up if this goal is somehow interrupted mid-consumption - see
        // CompanionHealingConsumption.cancel()'s own doc comment. A no-op on a normal
        // completion, since the consumption is already IDLE by then.
        this.consumption.cancel();
        // Safety net for the sprint flag set in start(): the normal path turns it off in tick()
        // the moment navigation finishes, but if this goal is interrupted before then (e.g. a
        // lower-priority-number goal like Sit(1) forcing it off mid-flee), tick() never gets that
        // chance. A no-op if already false.
        this.companion.setSprinting(false);
        // Safety net for markTrapped()'s own isAggressive() flag, covering every exit path -
        // including an interruption mid-Last-Stand, not just a normal completion. A no-op if
        // markTrapped() was never called this activation.
        this.companion.setAggressive(false);
    }

    private int countNearbyHostiles() {
        return this.threatSensor.scanThreats(THREAT_SCAN_RADIUS).size();
    }

    /** Marks this activation as genuinely trapped - sets fleeAbandoned (already-established
     *  meaning: give up on fleeing, heal wherever we are) AND companion.setAggressive(true)
     *  together, replacing the three separate fleeAbandoned assignments that used to exist
     *  independently in this file. The real vanilla Mob flag reuse here is deliberate, not
     *  incidental: CompanionKitingGoal already sets this exact same flag true/false across its
     *  own active lifetime specifically so CompanionActiveDefenseGoal skips itself while Kiting
     *  is handling combat - reusing it here makes that same guard automatically cover
     *  tickLastStandDefense() too, with zero changes needed to CompanionActiveDefenseGoal itself.
     *  Safe to reuse: CompanionKitingGoal and this goal can never be active at the same time
     *  (both claim Flag.MOVE, different priority numbers - GoalSelector's own flag mechanic makes
     *  them mutually exclusive by construction), so there's no risk of the two fighting over the
     *  same flag. */
    private void markTrapped() {
        this.fleeAbandoned = true;
        this.companion.setAggressive(true);
    }

    /** The real Trapped/Last-Stand fix (sub-milestone 4/5) - Peter's own ask, and a real gap
     *  traced through this goal's own flag mechanics, not guessed: CompanionEmergencyRetreatGoal
     *  holds Flag.MOVE for its entire lifetime, so CompanionMeleeAttackGoal (needs MOVE+LOOK)
     *  cannot run at all while trapped and healing in place - and CompanionActiveDefenseGoal
     *  (which CAN still run, claiming no flags) deliberately excludes companion.getTarget() from
     *  its own candidate search, specifically to avoid double-attacking whatever
     *  CompanionMeleeAttackGoal is already handling. In this trapped state, though,
     *  CompanionMeleeAttackGoal isn't running - so before this fix, NOTHING ever swung at the
     *  companion's own primary target while stuck healing in place, even if it was standing right
     *  next to it. Today's "Last Stand" was really "heal and hope."
     *
     *  Scans LAST_STAND_SCAN_RADIUS for hostiles that are chasing the companion
     *  (hostile.getTarget() == companion, the same real vanilla alert-propagation signal used
     *  throughout this feature), have line of sight, and are already within real melee attack
     *  range - deliberately NOT excluding the primary target this time, the entire point of this
     *  method existing. Among matches, picks the LOWEST current health (tie-broken by nearest
     *  distance) rather than nearest-distance-first the way CompanionActiveDefenseGoal does - a
     *  genuine "focus the weakest, kill it fastest" tactic to reduce the number of simultaneously
     *  active attackers as quickly as possible. Swings via the same real
     *  swing()+doHurtTarget()+isAttackReady() pattern already proven in
     *  CompanionKitingGoal/CompanionActiveDefenseGoal.
     *
     *  No double-attack risk against CompanionActiveDefenseGoal - see markTrapped()'s own doc
     *  comment for how companion.isAggressive() already guards against that for free. */
    private void tickLastStandDefense() {
        if (!this.companion.isAttackReady()) {
            return;
        }
        LivingEntity primary = this.companion.getTarget();
        Monster weakest = null;
        double weakestHealth = Double.MAX_VALUE;
        double weakestDistanceSqr = Double.MAX_VALUE;
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(LAST_STAND_SCAN_RADIUS)) {
            Monster hostile = reading.hostile();
            if (hostile.getTarget() != this.companion || !reading.hasLineOfSight() || !this.companion.isWithinMeleeAttackRange(hostile)) {
                continue;
            }
            double health = hostile.getHealth();
            if (health < weakestHealth || (health == weakestHealth && reading.distanceSqr() < weakestDistanceSqr)) {
                weakest = hostile;
                weakestHealth = health;
                weakestDistanceSqr = reading.distanceSqr();
            }
        }
        if (weakest == null) {
            return;
        }
        this.companion.swing(InteractionHand.MAIN_HAND);
        this.companion.doHurtTarget(weakest);
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] lastStand attack: target={} health={} primary={}",
                    weakest, weakestHealth, primary
            );
        }
    }
}
