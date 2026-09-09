package com.dorosz.dropzone.ai.social;

import java.util.Optional;

import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionBarkGoal extends Goal {
    private static final int CHECK_INTERVAL_TICKS = 200;

    private final CompanionEntity companion;
    private final TickThrottle throttle;
    private Boolean wasDay;

    public CompanionBarkGoal(CompanionEntity companion) {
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
        boolean isDay = serverLevel.isDay();
        if (this.wasDay == null) {
            this.wasDay = isDay;
            return;
        }
        Optional<String> trigger = transitionTriggerKey(this.wasDay, isDay);
        this.wasDay = isDay;
        trigger.ifPresent(this.companion::tryBark);
    }

    public static Optional<String> transitionTriggerKey(boolean wasDay, boolean isDay) {
        if (wasDay == isDay) {
            return Optional.empty();
        }
        return Optional.of(isDay ? "event.day" : "event.night");
    }
}
