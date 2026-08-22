package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;

/**
 * Thin gate over vanilla's own RangedBowAttackGoal (real source verified during planning - the
 * same goal AbstractSkeleton itself uses) - it already implements exactly the kiting behavior
 * CombatProfile.RANGED needs (approach until in range and seen, then strafe/back off rather
 * than close further) and already self-gates via isHoldingBow(), so most of the work here is
 * free. The only thing added is a defensive CombatProfile check - belt-and-suspenders alongside
 * the CombatProfile.MELEE filtering fix in CompanionEntity.trySwapToBetterMainhand() (which
 * should already prevent a Pure Melee companion from ever holding a bow in the first place),
 * mirroring how wantsToAttack() already layers a second friendly-fire safety net on top of
 * TamableAnimal's own owner-check elsewhere in this codebase.
 */
public class CompanionRangedAttackGoal extends RangedBowAttackGoal<CompanionEntity> {
    /** Matches CompanionWeaponSelectionGoal's own RANGED_PREFERRED_DISTANCE - the range this
     *  goal engages/kites at should agree with the distance the selection goal used to decide
     *  "ranged" was the right call in the first place. Originally 15 blocks (matching vanilla
     *  Skeleton's own tuned bow-goal radius) - raised to 50 per Peter's own explicit ask: a real
     *  charged player shot reaches about that far, and he wants the companion able to actually
     *  use that same range (still gated on real line-of-sight via RangedBowAttackGoal's own
     *  seeTime tracking - it only ever draws/fires while it can currently see the target, same
     *  mechanism, just a longer leash). Target ACQUISITION itself (e.g. CompanionAssistOwnerGoal
     *  noticing what the owner is currently fighting) already runs off the unrelated 64-block
     *  FOLLOW_RANGE attribute, so it already covered 50 blocks without needing a change - this
     *  was the one real bottleneck. */
    public static final float ATTACK_RADIUS = 50.0F;

    private final CompanionEntity companion;

    public CompanionRangedAttackGoal(CompanionEntity companion) {
        super(companion, 1.0D, 20, ATTACK_RADIUS);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        return this.companion.getProfile() != CombatProfile.MELEE && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getProfile() != CombatProfile.MELEE && super.canContinueToUse();
    }
}
