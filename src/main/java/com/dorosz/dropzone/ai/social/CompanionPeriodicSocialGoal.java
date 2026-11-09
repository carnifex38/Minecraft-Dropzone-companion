package com.dorosz.dropzone.ai.social;

import java.util.function.Consumer;

import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionPeriodicSocialGoal extends Goal {
    private static final int DEFAULT_CHECK_INTERVAL_TICKS = 200;

    private final CompanionEntity companion;
    private final int checkIntervalTicks;
    private final TickThrottle throttle;
    private final Consumer<CompanionEntity> action;

    public CompanionPeriodicSocialGoal(CompanionEntity companion, Consumer<CompanionEntity> action) {
        this(companion, DEFAULT_CHECK_INTERVAL_TICKS, action);
    }

    public CompanionPeriodicSocialGoal(CompanionEntity companion, int checkIntervalTicks, Consumer<CompanionEntity> action) {
        this.companion = companion;
        this.checkIntervalTicks = checkIntervalTicks;
        this.throttle = new TickThrottle(companion.getId() % checkIntervalTicks);
        this.action = action;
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
        if (!this.throttle.ready(serverLevel.getGameTime(), this.checkIntervalTicks)) {
            return;
        }
        this.action.accept(this.companion);
    }
}
