package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionEquipmentUpgradeGoal extends Goal {

    private static final long COOLDOWN_TICKS = 20L;

    private final CompanionEntity companion;
    private long lastCheck;

    public CompanionEquipmentUpgradeGoal(CompanionEntity companion) {
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastCheck < COOLDOWN_TICKS) {
            return false;
        }
        this.lastCheck = time;
        if (this.companion.getStance() == CombatStance.PASSIVE || this.companion.getTarget() == null) {
            return false;
        }

        return this.companion.trySwapToBetterMainhand();
    }

    @Override
    public boolean canContinueToUse() {

        return false;
    }
}
