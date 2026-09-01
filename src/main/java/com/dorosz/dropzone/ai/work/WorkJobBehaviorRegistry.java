package com.dorosz.dropzone.ai.work;

import java.util.EnumMap;
import java.util.Map;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.WorkJob;

public final class WorkJobBehaviorRegistry {
    private WorkJobBehaviorRegistry() {}

    private static final Map<WorkJob, WorkJobBehavior> BEHAVIORS = new EnumMap<>(WorkJob.class);

    public static void register(WorkJob job, WorkJobBehavior behavior) {
        BEHAVIORS.put(job, behavior);
    }

    @Nullable
    public static WorkJobBehavior get(WorkJob job) {
        return BEHAVIORS.get(job);
    }
}
