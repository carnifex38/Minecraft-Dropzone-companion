package com.dorosz.dropzone.ai.social;

import java.util.Optional;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionBarkDebugPayload;
import com.dorosz.dropzone.network.DebugPacketDistribution;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionBarkGoal extends Goal {
    private static final int CHECK_INTERVAL_TICKS = 200;
    private static final int DEBUG_PUBLISH_INTERVAL_TICKS = 20;

    private final CompanionEntity companion;
    private final TickThrottle throttle;
    private final TickThrottle debugThrottle;
    private Boolean wasDay;

    public CompanionBarkGoal(CompanionEntity companion) {
        this.companion = companion;
        this.throttle = new TickThrottle(companion.getId() % CHECK_INTERVAL_TICKS);
        this.debugThrottle = new TickThrottle(companion.getId() % DEBUG_PUBLISH_INTERVAL_TICKS);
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

        if (DebugSettings.hasBarkDebugViewers() && this.debugThrottle.ready(serverLevel.getGameTime(), DEBUG_PUBLISH_INTERVAL_TICKS)) {
            DebugPacketDistribution.sendToAuthorizedTrackingPlayers(
                    serverLevel, this.companion, DebugSettings::isBarkDebugEnabled,
                    new CompanionBarkDebugPayload(
                            this.companion.getId(), this.companion.getBarkCooldownSecondsRemaining(), this.companion.getChattinessPercent()
                    )
            );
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
