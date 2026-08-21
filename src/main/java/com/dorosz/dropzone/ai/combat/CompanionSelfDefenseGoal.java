package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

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
 */
public class CompanionSelfDefenseGoal extends HurtByTargetGoal {
    private final CompanionEntity companion;

    public CompanionSelfDefenseGoal(CompanionEntity companion) {
        super(companion);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        return this.companion.getStance() != CombatStance.PASSIVE && super.canUse();
    }
}
