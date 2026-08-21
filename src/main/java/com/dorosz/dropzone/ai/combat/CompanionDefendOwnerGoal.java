package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;

/**
 * Vanilla OwnerHurtByTargetGoal already targets whatever last hurt the owner
 * (owner.getLastHurtByMob()) - we only add the stance gate on top. Active at DEFENSIVE and
 * above (everything except PASSIVE). super.canUse() still populates the goal's own private
 * ownerLastHurtBy/timestamp fields its start() needs, so we must call it, not reimplement it -
 * same reasoning as CompanionFollowGoal's existing wrap of FollowOwnerGoal.
 */
public class CompanionDefendOwnerGoal extends OwnerHurtByTargetGoal {
    private final CompanionEntity companion;

    public CompanionDefendOwnerGoal(CompanionEntity companion) {
        super(companion);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        return this.companion.getStance() != CombatStance.PASSIVE && super.canUse();
    }
}
