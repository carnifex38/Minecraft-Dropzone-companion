package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.phys.AABB;

public class CompanionAssistAllyGoal extends TargetGoal {
    private static final double ALLY_SCAN_RADIUS = 24.0D;
    private static final int CHECK_INTERVAL_TICKS = 10;

    private static long scanInvocations;

    private final CompanionEntity companion;
    private final TickThrottle throttle;
    private LivingEntity allyTarget;

    public CompanionAssistAllyGoal(CompanionEntity companion) {
        super(companion, false);
        this.companion = companion;
        this.throttle = new TickThrottle(companion.getId() % CHECK_INTERVAL_TICKS);
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    public static long scanInvocations() {
        return scanInvocations;
    }

    public static void resetScanInvocations() {
        scanInvocations = 0L;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getStance() == CombatStance.PASSIVE) {
            return false;
        }
        if (!(this.companion.level() instanceof ServerLevel serverLevel)
                || !this.throttle.ready(serverLevel.getGameTime(), CHECK_INTERVAL_TICKS)) {
            return false;
        }
        scanInvocations++;
        AABB area = this.companion.getBoundingBox().inflate(ALLY_SCAN_RADIUS);
        for (CompanionEntity ally : this.companion.level().getEntitiesOfClass(CompanionEntity.class, area)) {
            if (ally == this.companion || !this.companion.isAlliedTo(ally)) {
                continue;
            }
            LivingEntity target = ally.getTarget();
            if (target != null
                    && target.isAlive()
                    && this.canAttack(target, TargetingConditions.DEFAULT)
                    && this.companion.wantsToAttack(target, ally)) {
                this.allyTarget = target;
                return true;
            }
        }
        return false;
    }

    @Override
    public void start() {
        this.mob.setTarget(this.allyTarget);
        super.start();
    }
}
