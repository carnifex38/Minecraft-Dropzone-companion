package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;

/**
 * Vanilla HurtByTargetGoal already retaliates against whatever last hurt this mob directly -
 * we only add the stance gate on top. Active at DEFENSIVE and above (everything except
 * PASSIVE) - a genuinely passive companion shouldn't fight back even in self-defense.
 *
 * setAlertOthers() (which makes a hit here also alert other same-owner companions to join in,
 * matching Wolf's own usage) is called at the registerGoals() call site, not here, since it's
 * a fluent builder-style call on the constructed instance rather than something this wrapper
 * needs to know about.
 *
 * Also reuses CompanionEntity.wantsToAttack() as a real friendly-fire backstop - real bug Peter
 * reported (two same-owner companions fighting each other): unlike OwnerHurtByTargetGoal/
 * OwnerHurtTargetGoal (which call wantsToAttack() natively), real vanilla HurtByTargetGoal never
 * consults it at all (confirmed via decompiled source - it only calls the restriction-aware
 * TargetGoal.canAttack() helper), so an accidental hit from ANY source (a sweep attack that
 * slipped past isAlliedTo() before that fix, a stray arrow, anything else) would otherwise still
 * trigger a real retaliation fight with zero guard against it.
 */
public class CompanionSelfDefenseGoal extends HurtByTargetGoal {
    private final CompanionEntity companion;

    public CompanionSelfDefenseGoal(CompanionEntity companion) {
        super(companion);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getStance() == CombatStance.PASSIVE || !super.canUse()) {
            return false;
        }
        LivingEntity attacker = this.companion.getLastHurtByMob();
        // wantsToAttack()'s own second parameter ("owner") is unused by CompanionEntity's real
        // override - self-defense has no genuine "owner" role to pass, this.companion is just a
        // harmless placeholder.
        return attacker == null || this.companion.wantsToAttack(attacker, this.companion);
    }
}
