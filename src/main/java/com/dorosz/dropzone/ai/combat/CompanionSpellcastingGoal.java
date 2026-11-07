package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.compat.SpellcastingIntegration.Role;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionSpells;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionSpellcastingGoal extends Goal {

    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final int MIN_CAST_INTERVAL_TICKS = 25;
    private static final int MAX_CAST_INTERVAL_TICKS = 45;
    private static final float HEAL_BELOW_HEALTH_FRACTION = 0.5F;

    private final CompanionEntity companion;
    private final Role role;
    private long nextCheckTick;

    public CompanionSpellcastingGoal(CompanionEntity companion, Role role) {
        this.companion = companion;
        this.role = role;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!CompanionSpells.isPresent()) {
            return false;
        }
        long now = this.companion.level().getGameTime();
        if (now < this.nextCheckTick) {
            return false;
        }
        this.nextCheckTick = now + CHECK_INTERVAL_TICKS;
        if (CompanionSpells.isCasting(this.companion)) {
            return false;
        }
        LivingEntity target = this.companion.getTarget();
        return switch (this.role) {
            case HEAL -> this.isHurtEnoughToHeal() && CompanionSpells.canCast(this.companion, this.role, target);
            case ATTACK -> !this.companion.fightsAsCaster() && this.canSee(target) && CompanionSpells.canCast(this.companion, this.role, target);
        };
    }

    @Override
    public void start() {
        boolean began = CompanionSpells.begin(this.companion, this.role, this.companion.getTarget());
        int interval = began
                ? MIN_CAST_INTERVAL_TICKS + this.companion.getRandom().nextInt(MAX_CAST_INTERVAL_TICKS - MIN_CAST_INTERVAL_TICKS + 1)
                : CHECK_INTERVAL_TICKS * 2;
        this.nextCheckTick = this.companion.level().getGameTime() + interval;
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.isAlive() && CompanionSpells.isCasting(this.companion);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (CompanionSpells.holdsStill(this.companion)) {
            this.companion.getNavigation().stop();
        }
    }

    @Override
    public void stop() {
        if (CompanionSpells.isCasting(this.companion)) {
            CompanionSpells.cancel(this.companion);
        }
    }

    private boolean isHurtEnoughToHeal() {
        return this.companion.getHealth() <= this.companion.getMaxHealth() * HEAL_BELOW_HEALTH_FRACTION;
    }

    private boolean canSee(LivingEntity target) {
        return target != null && target.isAlive() && this.companion.getSensing().hasLineOfSight(target);
    }
}
