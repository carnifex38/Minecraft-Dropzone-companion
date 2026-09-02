package com.dorosz.dropzone.ai.woodcutting;

import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;

public final class WoodCuttingJobBehavior implements WorkJobBehavior {
    @Override
    public boolean isActive(CompanionEntity companion) {
        return CompanionWoodCuttingController.isActive(companion);
    }

    @Override
    public void onGainControl(CompanionEntity companion) {
        CompanionWoodCuttingController.onGainControl(companion);
    }

    @Override
    public void tick(CompanionEntity companion) {
        CompanionWoodCuttingController.tick(companion);
    }

    @Override
    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionWoodCuttingController.onLoseControl(companion);
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        CompanionWoodCuttingController.debugReset(companion);
    }
}
