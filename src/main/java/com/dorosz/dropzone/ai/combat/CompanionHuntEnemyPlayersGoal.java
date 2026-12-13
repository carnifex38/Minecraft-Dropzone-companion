package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;

public class CompanionHuntEnemyPlayersGoal extends NearestAttackableTargetGoal<Player> {
    private static final double HUNT_RANGE = 16.0D;
    private static final double REACTIVE_RANGE_SQR = 8.0D * 8.0D;
    private static final int CHECK_INTERVAL_TICKS = 10;

    private final CompanionEntity companion;

    public CompanionHuntEnemyPlayersGoal(CompanionEntity companion) {
        super(companion, Player.class, CHECK_INTERVAL_TICKS, true, false, player -> companion.isEnemyPlayer(player));
        this.companion = companion;
    }

    @Override
    protected double getFollowDistance() {
        return HUNT_RANGE;
    }

    @Override
    public boolean canUse() {
        CombatStance stance = this.companion.getStance();
        if (!this.engagesEnemies(stance) || !this.companion.hasEnemyPlayers() || !super.canUse()) {
            return false;
        }
        return stance == CombatStance.AGGRESSIVE || this.companion.distanceToSqr(this.target) <= REACTIVE_RANGE_SQR;
    }

    @Override
    public boolean canContinueToUse() {
        return this.engagesEnemies(this.companion.getStance()) && super.canContinueToUse();
    }

    private boolean engagesEnemies(CombatStance stance) {
        return stance == CombatStance.AGGRESSIVE || stance == CombatStance.REACTIVE;
    }
}
