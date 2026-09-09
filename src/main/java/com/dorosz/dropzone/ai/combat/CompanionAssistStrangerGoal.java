package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.entity.CombatDuty;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

public class CompanionAssistStrangerGoal extends TargetGoal {
    private static final double STRANGER_SCAN_RADIUS = 24.0D;
    private static final int CHECK_INTERVAL_TICKS = 10;

    private final CompanionEntity companion;
    private final TickThrottle throttle;
    private Monster threatTarget;

    public CompanionAssistStrangerGoal(CompanionEntity companion) {
        super(companion, false);
        this.companion = companion;
        this.throttle = new TickThrottle(companion.getId() % CHECK_INTERVAL_TICKS);
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (this.companion.getStance() == CombatStance.PASSIVE
                || !this.companion.isCombatDutyEnabled(CombatDuty.ASSIST_STRANGERS)) {
            return false;
        }
        if (!(this.companion.level() instanceof ServerLevel serverLevel)
                || !this.throttle.ready(serverLevel.getGameTime(), CHECK_INTERVAL_TICKS)) {
            return false;
        }
        AABB area = this.companion.getBoundingBox().inflate(STRANGER_SCAN_RADIUS);
        for (Monster monster : this.companion.level().getEntitiesOfClass(Monster.class, area)) {
            LivingEntity victim = monster.getTarget();
            if (victim == null || !victim.isAlive() || this.companion.isAlliedTo(victim)) {
                continue;
            }
            boolean victimWorthHelping = victim instanceof Player || victim instanceof CompanionEntity;
            if (victimWorthHelping
                    && this.canAttack(monster, TargetingConditions.DEFAULT)
                    && this.companion.wantsToAttack(monster, victim)) {
                this.threatTarget = monster;
                return true;
            }
        }
        return false;
    }

    @Override
    public void start() {
        this.mob.setTarget(this.threatTarget);
        super.start();
    }
}
