package com.dorosz.dropzone.ai.social;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionPendingSpeechGoal extends Goal {
    private final CompanionEntity companion;

    public CompanionPendingSpeechGoal(CompanionEntity companion) {
        this.companion = companion;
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
        this.companion.tickPendingSpeech(serverLevel.getGameTime());
    }
}
