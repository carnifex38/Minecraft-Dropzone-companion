package com.dorosz.dropzone.ai.work;

import com.dorosz.dropzone.entity.CompanionEntity;

public interface WorkJobBehavior {
    boolean isDomainReady(CompanionEntity companion);

    void start(CompanionEntity companion);

    void tick(CompanionEntity companion);

    void stop(CompanionEntity companion);

    default void debugReset(CompanionEntity companion) {}
}
