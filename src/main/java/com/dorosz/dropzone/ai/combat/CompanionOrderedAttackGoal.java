package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.LowHealthResponse;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionOrderedAttackGoal extends Goal {
    public static final long ORDER_DURATION_TICKS = 20L * 90L;
    public static final double MAX_DISTANCE = 48.0D;
    private static final double MAX_DISTANCE_SQR = MAX_DISTANCE * MAX_DISTANCE;

    private final CompanionEntity companion;

    public CompanionOrderedAttackGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (this.belowItsLowHealthLine()) {
            this.companion.attackOrder().clear();
            return false;
        }
        if (this.liveTarget().isEmpty()) {
            this.companion.attackOrder().clear();
            return false;
        }
        return true;
    }

    @Override
    public void start() {
        this.liveTarget().ifPresent(this.companion::setTarget);
    }

    @Override
    public boolean canContinueToUse() {
        if (this.belowItsLowHealthLine()) {
            return false;
        }
        Optional<LivingEntity> target = this.liveTarget();
        return target.isPresent() && this.companion.getTarget() == target.get();
    }

    @Override
    public void stop() {
        boolean endedByLowHealth = this.belowItsLowHealthLine();
        if (!endedByLowHealth && this.liveTarget().isPresent()) {
            return;
        }
        UUID orderedId = this.companion.attackOrder().targetId().orElse(null);
        this.companion.attackOrder().clear();
        LivingEntity current = this.companion.getTarget();
        boolean stillOnTheOrderedTarget = current != null && current.getUUID().equals(orderedId);
        if (stillOnTheOrderedTarget && (!endedByLowHealth || this.companion.getStance() == CombatStance.PASSIVE)) {
            this.companion.setTarget(null);
        }
    }

    private boolean belowItsLowHealthLine() {
        return this.companion.isEmergencyRetreating()
                || (this.companion.getLowHealthResponse() != LowHealthResponse.STAND_GROUND && this.companion.isBelowRetreatHealth());
    }

    private Optional<LivingEntity> liveTarget() {
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return Optional.empty();
        }
        CompanionAttackOrder order = this.companion.attackOrder();
        if (!order.isActive(level.getGameTime())) {
            return Optional.empty();
        }
        return order.targetId()
                .map(level::getEntity)
                .filter(entity -> entity instanceof LivingEntity living
                        && living.isAlive()
                        && this.companion.distanceToSqr(living) <= MAX_DISTANCE_SQR)
                .map(entity -> (LivingEntity) entity);
    }
}
