package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;

/**
 * Vanilla FollowOwnerGoal already handles "has an owner, isn't sitting/leashed, is far enough
 * away" - we only add the mode gate on top, so STAY/WANDER/HOME can suppress following even
 * while owned and in range. super.canUse()/canContinueToUse() still populate FollowOwnerGoal's
 * own private owner field for its tick()/stop() to use, so we must call them (not reimplement).
 *
 * The `mode == FOLLOW` gate alone is also what keeps a just-dismissed companion from immediately
 * teleporting back to the owner: FollowOwnerGoal.tick()'s own teleport-to-owner safety net
 * (TamableAnimal.shouldTryTeleportToOwner(), overridden in CompanionEntity to use the player's
 * own Tether Distance setting - 12 blocks by default, real vanilla's own unconfigured value)
 * only ever runs once this goal has actually engaged, and CompanionDismissalGoal now switches
 * the companion into CompanionMode.HOME the moment it arrives home - so this goal's canUse() already returns false
 * before super.canUse() (and therefore the teleport safety net) is ever reached. An earlier
 * version of this fix used a separate hidden "stationedAtHome" flag instead of a real mode, since
 * dismissal originally left CompanionMode untouched on arrival; that split was removed once
 * dismissal started setting a real mode, since the existing mode gate here handles it for free -
 * see CompanionMode's own doc comment for the full story.
 */
public class CompanionFollowGoal extends FollowOwnerGoal {
    private final CompanionEntity companion;

    public CompanionFollowGoal(CompanionEntity companion, double speedModifier, float startDistance, float stopDistance) {
        super(companion, speedModifier, startDistance, stopDistance);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getMode() != CompanionMode.FOLLOW) {
            return false;
        }
        return super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getMode() == CompanionMode.FOLLOW && super.canContinueToUse();
    }
}
