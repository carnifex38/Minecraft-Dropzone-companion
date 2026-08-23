package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;

/**
 * Proactively hunts nearby hostile mobs - the one stance-tier (AGGRESSIVE) that doesn't wait
 * to be provoked. Deliberately does NOT reuse TargetGoal's default getFollowDistance(), which
 * reads the FOLLOW_RANGE attribute (64 blocks, sized for "how far can the pathfinder search",
 * not "how far should this companion go looking for a fight") - that would turn AGGRESSIVE
 * into "picks fights nearly anywhere it can path to," not a deliberately bounded hunt radius.
 *
 * canUse() also rejects whatever NearestAttackableTargetGoal.findTarget() picked if it isn't
 * actually engageable (CompanionThreatSensor.isEffectivelyEngageable()) - real bug Peter
 * reported (a zombie aggro'd from outside a fenced arena, no way in or out, that the companion
 * kept trying to engage anyway): NearestAttackableTargetGoal's own mustSee/mustReach
 * constructor flags exist, but verified against real decompiled source that mustReach is
 * effectively dead code for THIS class specifically - findTarget() picks purely by
 * TargetingConditions.test() (distance/LOS/alive/team), and canContinueToUse() never calls the
 * TargetGoal.canAttack(potentialTarget, targetPredicate) method mustReach's own reachability
 * cache lives in at all - so "nearest visible" was always genuinely all that mattered here,
 * fence or no fence. Rejecting the pick here (before start() ever calls setTarget()) is what
 * stops AGGRESSIVE hunting from instantly re-grabbing the exact same unreachable hostile the
 * instant CompanionTargetReachabilityGoal gives up on it elsewhere - without this, the two
 * goals would fight each other in a multi-second release/reacquire loop instead of the
 * companion cleanly giving up and going idle until something reachable shows up.
 */
public class CompanionHuntHostilesGoal extends NearestAttackableTargetGoal<Monster> {
    /** How far the companion will look for a hostile to proactively engage, in blocks. */
    private static final double HUNT_RANGE = 16.0D;

    private final CompanionEntity companion;
    private final CompanionThreatSensor threatSensor;

    public CompanionHuntHostilesGoal(CompanionEntity companion) {
        super(companion, Monster.class, true);
        this.companion = companion;
        this.threatSensor = new CompanionThreatSensor(companion);
    }

    @Override
    protected double getFollowDistance() {
        return HUNT_RANGE;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getStance() != CombatStance.AGGRESSIVE || !super.canUse()) {
            return false;
        }
        // this.target is NearestAttackableTargetGoal's own protected field (super.canUse() just
        // populated it via findTarget()) - accessible directly here, same as everywhere else in
        // this project protected vanilla fields are reused rather than reached around.
        return this.target == null || this.threatSensor.isEffectivelyEngageable(this.target);
    }
}
