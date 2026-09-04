package com.dorosz.dropzone.ai.fishing;

import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.entity.CompanionEntity;

public final class FishingJobBehavior implements WorkJobBehavior {
    @Override
    public boolean isActive(CompanionEntity companion) {
        return CompanionFishingController.isActive(companion);
    }

    @Override
    public void onGainControl(CompanionEntity companion) {
        CompanionFishingController.onGainControl(companion);
    }

    @Override
    public void tick(CompanionEntity companion) {
        CompanionFishingController.tick(companion);
    }

    @Override
    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionFishingController.onLoseControl(companion, reason);
    }

    @Override
    public void debugReset(CompanionEntity companion) {
        CompanionFishingController.debugReset(companion);
    }
}
