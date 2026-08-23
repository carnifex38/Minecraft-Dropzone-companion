package com.dorosz.dropzone.ai.combat;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;

/**
 * General safety net against a genuinely unreachable combat target - Peter's own reported bug:
 * a zombie outside a fenced arena (no way in, no way out) got aggro'd onto the companion, which
 * then kept trying to engage it instead of switching to something it could actually fight.
 *
 * Why this needs to be its own goal rather than a tweak to the four target-selector goals
 * themselves: three of the four (CompanionSelfDefenseGoal/CompanionDefendOwnerGoal/
 * CompanionAssistOwnerGoal, wrapping vanilla HurtByTargetGoal/OwnerHurtByTargetGoal/
 * OwnerHurtTargetGoal) pick their target from a single specific source (whoever last hurt the
 * companion/owner, or whatever the owner is currently fighting) with no "nearest candidate"
 * concept at all to filter - there's nothing to reject-and-try-the-next-one there, only
 * accept-this-one-or-nothing. And per real vanilla TargetGoal.canContinueToUse() (verified
 * against decompiled source, not guessed): once ANY of the four has set a target, continuing to
 * hold it only re-checks the target is alive/in-follow-range/[recently-]seen - reachability is
 * never reconsidered once a target is already assigned, by any of them. So a target that starts
 * reachable and later isn't (or was never reachable to begin with, for the three retaliation-
 * style goals with no reachability check of their own at all) would otherwise stay locked in
 * forever. CompanionHuntHostilesGoal got its own dedicated fix instead (rejecting an unreachable
 * pick before it's ever assigned, see that class's own doc) since AGGRESSIVE hunting genuinely
 * does have a "try the next candidate" concept available - but this goal is still what recovers
 * from the other three, and from a target that was reachable when picked but stopped being so.
 *
 * No MOVE/LOOK/TARGET flags (mirrors CompanionWeaponSelectionGoal/CompanionEquipmentUpgradeGoal's
 * own precedent exactly - a side-effecting check, not an ongoing behavior) - canUse() always
 * returns false so this goal is never actually "running," it just gets a free, ordered,
 * once-per-tick hook via GoalSelector's own canUse() evaluation. Registered at the same priority
 * as CompanionWeaponSelectionGoal for the same reason that one is: low enough to run before the
 * attack/kiting goals below decide anything this tick.
 *
 * Self-throttled (CHECK_COOLDOWN_TICKS, same 20-tick idiom CompanionWeaponSelectionGoal already
 * uses) since a real path computation isn't free, and requires UNREACHABLE_CONFIRM_CHECKS
 * consecutive unreachable readings against the SAME target - not just one - before concluding
 * it's genuinely stuck. That's a direct, deliberate mitigation for the real airborne-tick
 * PathNavigation.createPath() null-quirk this whole project has hit (and fixed) twice already
 * (CompanionWeaponSelectionGoal's own sword/bow oscillation bug, CompanionEmergencyRetreatGoal's
 * silent flee failure): a single unlucky reading while merely mid-jump must never look identical
 * to a genuinely unreachable target. Spread ~20 ticks apart rather than retried back-to-back
 * same-tick, so it's very unlikely for every confirm attempt to land on an airborne tick.
 *
 * That mitigation alone turned out to be insufficient the first time this shipped - Peter
 * reported "kiting is broken" (this goal was switching targets away from a real, walkable
 * hostile) and the debug log showed the SAME target being flagged unreachableStreak=3/3 and
 * switched away from repeatedly during active combat, where the companion can genuinely be
 * airborne often enough that spacing checks 20 ticks apart doesn't help if most of those ticks
 * are ALSO airborne. Fixed properly in canUse() by additionally checking
 * CompanionThreatSensor.canCheckReachabilityNow() before trusting (and advancing the streak on)
 * a negative reading - see that method's own doc comment for the full story.
 */
public class CompanionTargetReachabilityGoal extends Goal {
    private static final long CHECK_COOLDOWN_TICKS = 20L;
    /** How many consecutive throttled checks against the SAME target must all come back
     *  unreachable before this goal acts - see this class's own doc comment for why more than
     *  one is required. Reset to zero the instant the target changes (a fresh target gets a
     *  fresh streak, never inherits a count run up against a different mob) or becomes engageable
     *  again even once. */
    private static final int UNREACHABLE_CONFIRM_CHECKS = 3;
    /** Same distance CompanionThreatSensor already uses to classify a melee threat as currently
     *  relevant - reused for candidate replacement search rather than inventing a second "how far
     *  to look for something better" number that could silently drift out of sync with it. */
    private static final double CANDIDATE_SCAN_RADIUS = CompanionThreatSensor.MELEE_THREAT_RADIUS;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    private long lastCheck;
    @Nullable
    private LivingEntity streakTarget;
    private int unreachableStreak;

    public CompanionTargetReachabilityGoal(CompanionEntity companion) {
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    @Override
    public boolean canUse() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastCheck < CHECK_COOLDOWN_TICKS) {
            return false;
        }

        LivingEntity target = this.companion.getTarget();
        if (target == null) {
            this.lastCheck = time;
            this.streakTarget = null;
            this.unreachableStreak = 0;
            return false;
        }

        boolean engageable = this.threatSensor.isEffectivelyEngageable(target);
        // Real regression Peter reported ("kiting is broken") right after this filter shipped:
        // root-caused to CompanionThreatSensor.canCheckReachabilityNow()'s own airborne-tick
        // quirk (see that method's own doc comment for the full story). A TRUE reading never needs
        // this guard - it can only come from a shortcut or a real completed search, none of which
        // airborne state can fabricate - but a FALSE one needs corroboration that a real pathfind
        // actually got the chance to run, or an airborne moment could wrongly consume a whole
        // confirm-streak slot against a target that's perfectly fine. Deliberately NOT advancing
        // lastCheck here either - retry again next tick (cheap) rather than losing a whole
        // CHECK_COOLDOWN_TICKS window to an inconclusive reading.
        if (!engageable && !this.threatSensor.canCheckReachabilityNow()) {
            return false;
        }
        this.lastCheck = time;

        if (engageable) {
            this.streakTarget = null;
            this.unreachableStreak = 0;
            return false;
        }

        if (target != this.streakTarget) {
            this.streakTarget = target;
            this.unreachableStreak = 0;
        }
        this.unreachableStreak++;

        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] targetReachability: target={} unreachableStreak={}/{}",
                    target, this.unreachableStreak, UNREACHABLE_CONFIRM_CHECKS
            );
        }

        if (this.unreachableStreak < UNREACHABLE_CONFIRM_CHECKS) {
            return false;
        }

        // Confirmed stuck - reset the streak (a freshly-assigned target, replacement or not,
        // deserves its own fresh confirmation window) and act.
        this.streakTarget = null;
        this.unreachableStreak = 0;

        Monster replacement = this.findReachableReplacement(target);
        if (replacement != null) {
            this.companion.setTarget(replacement);
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] targetReachability: switching stuck target={} -> replacement={}", target, replacement);
            }
        } else {
            this.companion.setTarget(null);
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] targetReachability: giving up on stuck target={}, no reachable replacement nearby", target);
            }
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        // Same reasoning as CompanionWeaponSelectionGoal - everything already happened as a side
        // effect inside canUse(), there is nothing left to keep running.
        return false;
    }

    /** Nearest OTHER hostile within CANDIDATE_SCAN_RADIUS that the companion could actually
     *  fight right now (CompanionThreatSensor.isEffectivelyEngageable()) - a single linear scan
     *  that only pays for the real reachability/LOS check on a candidate that could actually beat
     *  the current best (strictly closer by straight-line distance), so this doesn't run a full
     *  pathfind against every nearby hostile, just the ones worth checking. */
    @Nullable
    private Monster findReachableReplacement(LivingEntity currentTarget) {
        Monster best = null;
        double bestDistanceSqr = Double.MAX_VALUE;
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(CANDIDATE_SCAN_RADIUS)) {
            Monster candidate = reading.hostile();
            if (candidate == currentTarget || reading.distanceSqr() >= bestDistanceSqr) {
                continue;
            }
            if (this.threatSensor.isEffectivelyEngageable(candidate)) {
                best = candidate;
                bestDistanceSqr = reading.distanceSqr();
            }
        }
        return best;
    }
}
