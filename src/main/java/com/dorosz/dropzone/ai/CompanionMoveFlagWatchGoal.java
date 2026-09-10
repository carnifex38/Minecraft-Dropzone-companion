package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionMoveFlagWatchGoal extends Goal {
    private final CompanionEntity companion;
    private String lastHolder = "none";

    public CompanionMoveFlagWatchGoal(CompanionEntity companion) {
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
        if (!DebugSettings.hasPathDebugViewers()) {
            return;
        }
        String currentHolder = this.companion.goalSelector.getAvailableGoals().stream()
                .filter(wrapped -> wrapped.isRunning() && wrapped.getFlags().contains(Goal.Flag.MOVE))
                .map(wrapped -> wrapped.getGoal().getClass().getSimpleName() + "(prio=" + wrapped.getPriority() + ")")
                .findFirst()
                .orElse("none");
        if (!currentHolder.equals(this.lastHolder)) {
            Dropzone.LOGGER.info("[dropzone-follow] {} MOVE flag holder changed: {} -> {}",
                    this.companion.getUUID(), this.lastHolder, currentHolder);
            this.lastHolder = currentHolder;
        }
    }
}
