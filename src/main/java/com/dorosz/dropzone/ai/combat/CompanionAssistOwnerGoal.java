package com.dorosz.dropzone.ai.combat;

import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;

public class CompanionAssistOwnerGoal extends OwnerHurtTargetGoal {
    private final CompanionEntity companion;
    @Nullable
    private LivingEntity struckThroughABodyPart;

    public CompanionAssistOwnerGoal(CompanionEntity companion) {
        super(companion);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        this.struckThroughABodyPart = null;
        if (!this.stanceAssists()) {
            return false;
        }
        if (super.canUse()) {
            return true;
        }
        LivingEntity owner = this.companion.getOwner();
        Optional<LivingEntity> struck = this.companion.ownerStrikes().recent(this.companion.level());
        if (owner == null
                || struck.isEmpty()
                || !this.canAttack(struck.get(), TargetingConditions.DEFAULT)
                || !this.companion.wantsToAttack(struck.get(), owner)) {
            return false;
        }
        this.struckThroughABodyPart = struck.get();
        return true;
    }

    @Override
    public void start() {
        if (this.struckThroughABodyPart == null) {
            super.start();
            return;
        }
        this.companion.setTarget(this.struckThroughABodyPart);
        this.companion.ownerStrikes().forget();
    }

    @Override
    public boolean canContinueToUse() {
        return this.stanceAssists() && super.canContinueToUse();
    }

    private boolean stanceAssists() {
        CombatStance stance = this.companion.getStance();
        return stance == CombatStance.REACTIVE || stance == CombatStance.AGGRESSIVE;
    }
}
