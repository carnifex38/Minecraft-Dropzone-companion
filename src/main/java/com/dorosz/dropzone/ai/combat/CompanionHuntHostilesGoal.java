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
 */
public class CompanionHuntHostilesGoal extends NearestAttackableTargetGoal<Monster> {
    /** How far the companion will look for a hostile to proactively engage, in blocks. */
    private static final double HUNT_RANGE = 16.0D;

    private final CompanionEntity companion;

    public CompanionHuntHostilesGoal(CompanionEntity companion) {
        super(companion, Monster.class, true);
        this.companion = companion;
    }

    @Override
    protected double getFollowDistance() {
        return HUNT_RANGE;
    }

    @Override
    public boolean canUse() {
        return this.companion.getStance() == CombatStance.AGGRESSIVE && super.canUse();
    }
}
