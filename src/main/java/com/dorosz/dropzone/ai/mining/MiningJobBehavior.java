package com.dorosz.dropzone.ai.mining;

import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;

public final class MiningJobBehavior implements WorkJobBehavior {
    @Override
    public boolean isActive(CompanionEntity companion) {
        return CompanionMiningController.isActive(companion);
    }

    @Override
    public void onGainControl(CompanionEntity companion) {
        CompanionMiningController.onGainControl(companion);
    }

    @Override
    public void tick(CompanionEntity companion) {
        CompanionMiningController.tick(companion);
    }

    @Override
    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionMiningController.onLoseControl(companion, reason);
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        CompanionMiningController.debugReset(companion);
    }
}
