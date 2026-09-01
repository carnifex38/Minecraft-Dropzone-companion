package com.dorosz.dropzone.ai.work;

import com.dorosz.dropzone.entity.CompanionEntity;

public interface WorkJobBehavior {
    boolean isActive(CompanionEntity companion);

    void onGainControl(CompanionEntity companion);

    void tick(CompanionEntity companion);

    void onLoseControl(CompanionEntity companion, ControlLossReason reason);

    default void debugReset(CompanionEntity companion) {}
}
