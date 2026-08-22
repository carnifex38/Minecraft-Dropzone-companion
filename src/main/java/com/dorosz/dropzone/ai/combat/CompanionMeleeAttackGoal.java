package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/**
 * Thin gate over vanilla's own MeleeAttackGoal - registered instead of the raw vanilla goal so
 * a Pure Ranged companion (CombatProfile.RANGED) can never melee even if its target ends up
 * adjacent ("Never switch to melee," per the profile's own spec). Every other profile allows
 * melee. Mirrors this package's own established pattern (wrap a vanilla goal, add a gate) used
 * by every existing goal here.
 */
public class CompanionMeleeAttackGoal extends MeleeAttackGoal {
    private final CompanionEntity companion;

    public CompanionMeleeAttackGoal(CompanionEntity companion, double speedModifier, boolean followingTargetEvenIfNotSeen) {
        super(companion, speedModifier, followingTargetEvenIfNotSeen);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        return this.canWieldMelee() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.canWieldMelee() && super.canContinueToUse();
    }

    /**
     * Never active while RANGED forbids melee outright, or while MAINHAND has already been
     * switched to a bow (CompanionWeaponSelectionGoal's own job). Checked in BOTH canUse() and
     * canContinueToUse() - not just canUse() - because, unlike a vanilla mob with a fixed
     * weapon, this companion can have its MAINHAND changed out from under an ALREADY-RUNNING
     * goal mid-fight. Without also gating canContinueToUse() here, this goal would keep holding
     * the shared MOVE/LOOK flags after CompanionWeaponSelectionGoal switched it to a bow -
     * CompanionMeleeAttackGoal and CompanionRangedAttackGoal share the same goalSelector
     * priority, so once one is running the other can never start regardless of what it's
     * equipped with. Confirmed via Peter's own Melee-First Hybrid test: the weapon visibly
     * swapped to a bow, but it never actually fired one - this was why. RangedBowAttackGoal
     * already self-guards the mirror case via its own isHoldingBow() check inside
     * canContinueToUse() (verified against real decompiled source during planning) - this is
     * the missing symmetric half vanilla's own MeleeAttackGoal never needed, since vanilla mobs
     * don't swap weapon category while already fighting.
     */
    private boolean canWieldMelee() {
        return this.companion.getProfile() != CombatProfile.RANGED
                && !CompanionEntity.isRangedWeapon(this.companion.getItemBySlot(EquipmentSlot.MAINHAND));
    }
}
