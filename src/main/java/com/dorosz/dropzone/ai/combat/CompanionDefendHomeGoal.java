package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.HomeDuty;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;

/**
 * Base Defense (M5) - Peter's own spec: "attack hostiles entering HomeRadius, but NEVER chase
 * past the radius boundary (drop aggro, return to HomePos if a mob flees out)." Same shape as
 * CompanionHuntHostilesGoal (a proactive NearestAttackableTargetGoal, not reactive-to-being-hurt),
 * but scoped to a live-synced HomeRadius sphere around HomePos rather than a fixed radius around
 * the companion's own drifting position.
 *
 * Gated on stance != PASSIVE (DEFENSIVE and above), NOT AGGRESSIVE specifically - matches
 * CompanionSelfDefenseGoal/CompanionDefendOwnerGoal's own gate, not CompanionHuntHostilesGoal's.
 * Looking at how the four existing target-selector goals actually split: the != PASSIVE gate
 * covers goals that react to an already-presented threat (self hurt, owner hurt); AGGRESSIVE-only
 * gates the one goal that proactively searches for a fight with zero provocation
 * (CompanionHuntHostilesGoal). A hostile entering HomeRadius is structurally a presented-threat
 * event, geographically scoped rather than damage-scoped - the same category as "being hit," not
 * "going looking for trouble" - and toggling the DEFEND_HOME duty on is itself the player's own
 * deliberate "defend this location" instruction, a separate axis from general combat eagerness.
 *
 * Real, easy-to-miss distinction found during planning: TargetGoal.canAttack(target,
 * TargetingConditions) (the protected 2-arg helper HurtByTargetGoal-based goals like
 * CompanionSelfDefenseGoal call) already includes a Mob.isWithinRestriction() check for free - but
 * NearestAttackableTargetGoal (what this class and CompanionHuntHostilesGoal extend) never calls
 * that helper at all; its own findTarget() uses a completely separate TargetingConditions
 * mechanism with zero restriction-awareness. Worse, TargetGoal.canContinueToUse() (inherited,
 * never overridden by NearestAttackableTargetGoal) calls only the plain one-arg
 * Mob.canAttack(LivingEntity) (peaceful-difficulty/invulnerability/visibility only) - never
 * isWithinRestriction() either - and its own distance check measures from the companion's own
 * live, drifting position, not HomePos. None of that gives "never chase past HomeRadius" for
 * free; both canUse() and canContinueToUse() below build it explicitly.
 *
 * getFollowDistance() deliberately returns a fixed ceiling (MAX_HOME_RADIUS), never the live
 * getHomeRadius() - NearestAttackableTargetGoal's own constructor calls getFollowDistance()
 * synchronously while building targetConditions, BEFORE this class's own `companion` field is
 * even assigned (that assignment happens in this constructor's body, after the mandatory
 * super(...) call returns) - a live read here wouldn't just freeze at whatever HomeRadius was at
 * entity-construction time, it would NPE. This fixed ceiling only bounds the internal candidate-
 * search net (findTarget()'s AABB + TargetingConditions range); it is NOT what enforces the real
 * boundary - isWithinRestriction() below does that, fed fresh every tick by
 * CompanionEntity.syncMovementRestriction(), so widening HomeRadius via the slider takes effect
 * immediately with zero staleness, exactly like CompanionHomeWanderGoal/CompanionBedSleepGoal's
 * own precedent from M4.
 *
 * Registered AHEAD of CompanionHuntHostilesGoal (registerGoals(): this goal at target-selector
 * priority 4, HuntHostiles shifted to 5) - real vanilla WrappedGoal.canBeReplacedBy only lets a
 * strictly LOWER priority number preempt an already-running goal, so this ordering guarantees
 * AGGRESSIVE-stance hunting can never hijack an in-progress home-defense fight and carry it past
 * the boundary using HuntHostiles' own boundary-unaware inherited canContinueToUse(). The reverse
 * is still correctly allowed: this goal (4) CAN preempt an in-progress HuntHostiles (5) chase the
 * instant a separate hostile enters HomeRadius - the behaviorally correct direction.
 */
public class CompanionDefendHomeGoal extends NearestAttackableTargetGoal<Monster> {
    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    public CompanionDefendHomeGoal(CompanionEntity companion) {
        super(companion, Monster.class, true);
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    @Override
    protected double getFollowDistance() {
        return CompanionEntity.MAX_HOME_RADIUS;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getMode() != CompanionMode.HOME
                || !this.companion.isDutyEnabled(HomeDuty.DEFEND_HOME)
                || this.companion.getStance() == CombatStance.PASSIVE
                || !super.canUse()) {
            return false;
        }
        // super.canUse() -> findTarget() has zero isWithinRestriction() awareness (see this
        // class's own doc comment) - a candidate right at/past the real boundary could otherwise
        // slip through the initial pick, since getFollowDistance() above is a fixed 64-block
        // ceiling, not the live HomeRadius.
        if (this.target != null && !this.companion.isWithinRestriction(this.target.blockPosition())) {
            return false;
        }
        return this.target == null || this.threatSensor.isEffectivelyEngageable(this.target);
    }

    @Override
    public boolean canContinueToUse() {
        if (this.companion.getMode() != CompanionMode.HOME
                || !this.companion.isDutyEnabled(HomeDuty.DEFEND_HOME)
                || this.companion.getStance() == CombatStance.PASSIVE) {
            return false;
        }
        // Reads companion.getTarget() LIVE, not a cached field - mirrors real
        // TargetGoal.canContinueToUse()'s own precedent of preferring the live target over any
        // cache. This is what makes CompanionTargetReachabilityGoal's own restriction-unaware
        // replacement search (see that goal's own class doc) self-resolving: if it swaps the live
        // target out from under this goal, whatever the target becomes gets re-validated against
        // isWithinRestriction() on the very next tick regardless of who set it, dropping an
        // out-of-bounds swap before any real chase distance accumulates.
        LivingEntity target = this.companion.getTarget();
        if (target == null || !this.companion.canAttack(target)) {
            return false;
        }
        // The real, always-current "never chase past the boundary" enforcement - Peter's own
        // "drop aggro" wording, verbatim. Returning false here lets the inherited TargetGoal.stop()
        // clear the target; no dedicated "walk back to HomePos" behavior is needed on top of
        // that - CompanionHomeWanderGoal/CompanionBedSleepGoal (M4) are already bounded to this
        // same live restriction, so the companion naturally settles back into its territory.
        return this.companion.isWithinRestriction(target.blockPosition());
    }
}
