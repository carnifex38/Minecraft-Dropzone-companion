package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.dorosz.dropzone.compat.SpellcastingIntegration.Readiness;
import com.dorosz.dropzone.compat.SpellcastingIntegration.Role;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionSpells;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;

public class CompanionSpellcastingGoal extends Goal {

    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final int MIN_CAST_INTERVAL_TICKS = 25;
    private static final int MAX_CAST_INTERVAL_TICKS = 45;
    private static final float HEAL_BELOW_HEALTH_FRACTION = 0.5F;
    private static final double ALLY_SCAN_RADIUS = 24.0D;
    private static final double THREAT_RANGE = 16.0D;

    private final CompanionEntity companion;
    private final Role role;
    private final CompanionThreatSensor threatSensor;
    private long nextCheckTick;
    private LivingEntity enemy;
    private List<LivingEntity> allies = List.of();

    public CompanionSpellcastingGoal(CompanionEntity companion, Role role) {
        this.companion = companion;
        this.role = role;
        this.threatSensor = new CompanionThreatSensor(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        CombatProfile profile = this.companion.getProfile();
        if (!CompanionSpells.isPresent() || !profile.castsSpells()) {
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
        return switch (this.role) {
            case HEAL -> profile.healsAllies() ? this.prepareAllyHeal() : this.prepareSelfHeal();
            case BUFF -> profile.buffsWhenFightsStart() && this.prepareBuff();
            case ATTACK -> this.prepareAttack();
        };
    }

    @Override
    public void start() {
        boolean began = CompanionSpells.begin(this.companion, this.role, this.enemy, this.allies);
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
        if (CompanionSpells.isInTimedCast(this.companion)) {
            this.companion.getNavigation().stop();
        }
    }

    @Override
    public void stop() {
        if (CompanionSpells.isCasting(this.companion)) {
            CompanionSpells.cancel(this.companion);
        }
    }

    private boolean prepareSelfHeal() {
        this.enemy = this.companion.getTarget();
        this.allies = List.of(this.companion);
        return this.isHurtEnoughToHeal() && CompanionSpells.canCast(this.companion, this.role, this.enemy, this.allies);
    }

    private boolean prepareAllyHeal() {
        this.allies = CompanionAllies.hurtFirst(this.companion, ALLY_SCAN_RADIUS);
        if (this.allies.isEmpty() || CompanionSpells.readiness(this.companion, this.role) != Readiness.READY) {
            return false;
        }
        this.enemy = this.currentThreat();
        return CompanionSpells.canCast(this.companion, this.role, this.enemy, this.allies);
    }

    private boolean prepareBuff() {
        this.enemy = this.currentThreat();
        if (this.enemy == null || CompanionSpells.readiness(this.companion, this.role) != Readiness.READY) {
            return false;
        }
        this.allies = CompanionAllies.ownerFirst(this.companion, ALLY_SCAN_RADIUS);
        return CompanionSpells.canCast(this.companion, this.role, this.enemy, this.allies);
    }

    private boolean prepareAttack() {
        this.enemy = this.companion.getTarget();
        this.allies = List.of(this.companion);
        return !this.companion.fightsAsCaster() && this.canSee(this.enemy) && CompanionSpells.canCast(this.companion, this.role, this.enemy, this.allies);
    }

    private boolean isHurtEnoughToHeal() {
        return this.companion.getHealth() <= this.companion.getMaxHealth() * HEAL_BELOW_HEALTH_FRACTION;
    }

    private boolean canSee(@Nullable LivingEntity target) {
        return target != null && target.isAlive() && this.companion.getSensing().hasLineOfSight(target);
    }

    @Nullable
    private LivingEntity currentThreat() {
        LivingEntity target = this.companion.getTarget();
        if (target != null && target.isAlive()) {
            return target;
        }
        Monster nearest = null;
        double nearestDistanceSqr = Double.MAX_VALUE;
        for (CompanionThreatSensor.ThreatReading reading : this.threatSensor.scanThreats(CompanionThreatSensor.MELEE_THREAT_RADIUS)) {
            Monster hostile = reading.hostile();
            LivingEntity victim = hostile.getTarget();
            if (hostile.isAlive() && victim != null && (victim == this.companion || this.companion.isAlliedTo(victim))
                    && reading.distanceSqr() <= THREAT_RANGE * THREAT_RANGE && reading.distanceSqr() < nearestDistanceSqr) {
                nearest = hostile;
                nearestDistanceSqr = reading.distanceSqr();
            }
        }
        return nearest;
    }
}
