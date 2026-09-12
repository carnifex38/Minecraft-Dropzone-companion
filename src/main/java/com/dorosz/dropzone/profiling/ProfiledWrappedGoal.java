package com.dorosz.dropzone.profiling;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

public final class ProfiledWrappedGoal extends WrappedGoal {
    private final String canUseBucket;
    private final String canContinueBucket;
    private final String startBucket;
    private final String tickBucket;

    public ProfiledWrappedGoal(int priority, Goal goal) {
        super(priority, goal);
        String name = goal.getClass().getSimpleName();
        this.canUseBucket = AiProfiler.GOAL_PREFIX + name + ".canUse";
        this.canContinueBucket = AiProfiler.GOAL_PREFIX + name + ".canContinueToUse";
        this.startBucket = AiProfiler.GOAL_PREFIX + name + ".start";
        this.tickBucket = AiProfiler.GOAL_PREFIX + name + ".tick";
    }

    public static void wrapAll(GoalSelector selector) {
        Set<WrappedGoal> goals = selector.getAvailableGoals();
        List<WrappedGoal> originals = new ArrayList<>(goals);
        goals.clear();
        for (WrappedGoal original : originals) {
            goals.add(original instanceof ProfiledWrappedGoal
                    ? original
                    : new ProfiledWrappedGoal(original.getPriority(), original.getGoal()));
        }
    }

    @Override
    public boolean canUse() {
        long started = AiProfiler.start();
        try {
            return super.canUse();
        } finally {
            AiProfiler.record(this.canUseBucket, started);
        }
    }

    @Override
    public boolean canContinueToUse() {
        long started = AiProfiler.start();
        try {
            return super.canContinueToUse();
        } finally {
            AiProfiler.record(this.canContinueBucket, started);
        }
    }

    @Override
    public void start() {
        long started = AiProfiler.start();
        try {
            super.start();
        } finally {
            AiProfiler.record(this.startBucket, started);
        }
    }

    @Override
    public void tick() {
        long started = AiProfiler.start();
        try {
            super.tick();
        } finally {
            AiProfiler.record(this.tickBucket, started);
        }
    }
}
