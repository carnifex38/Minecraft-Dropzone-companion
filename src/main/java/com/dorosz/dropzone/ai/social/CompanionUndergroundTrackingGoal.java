package com.dorosz.dropzone.ai.social;

import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionUndergroundTrackingGoal extends Goal {
    private static final int CHECK_INTERVAL_TICKS = 200;

    private final CompanionEntity companion;
    private final TickThrottle throttle;

    public CompanionUndergroundTrackingGoal(CompanionEntity companion) {
        this.companion = companion;
        this.throttle = new TickThrottle(companion.getId() % CHECK_INTERVAL_TICKS);
    }

    @Override
    public boolean canUse() {
        return true;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!(this.companion.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!this.throttle.ready(serverLevel.getGameTime(), CHECK_INTERVAL_TICKS)) {
            return;
        }
        this.companion.tickUndergroundTracking();
    }
}
