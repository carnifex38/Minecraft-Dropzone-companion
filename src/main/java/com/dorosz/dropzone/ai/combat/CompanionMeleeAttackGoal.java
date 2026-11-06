package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

public class CompanionMeleeAttackGoal extends MeleeAttackGoal {
    private final CompanionEntity companion;

    public CompanionMeleeAttackGoal(CompanionEntity companion, double speedModifier, boolean followingTargetEvenIfNotSeen) {
        super(companion, speedModifier, followingTargetEvenIfNotSeen);
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.canWieldMelee() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.canWieldMelee() && super.canContinueToUse();
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (this.companion.isHoldingGuard()) {
            return;
        }
        super.checkAndPerformAttack(target);
    }

    private boolean canWieldMelee() {
        return this.companion.getProfile() != CombatProfile.RANGED
                && !CompanionEntity.isRangedWeapon(this.companion.getItemBySlot(EquipmentSlot.MAINHAND));
    }
}
