package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;

public class CompanionSitWhenOrderedToGoal extends SitWhenOrderedToGoal {
    private final CompanionEntity companion;

    public CompanionSitWhenOrderedToGoal(CompanionEntity companion) {
        super(companion);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        boolean canUse = super.canUse();
        if (canUse && DebugSettings.hasPathDebugViewers()) {
            LivingEntity owner = this.companion.getOwner();
            Dropzone.LOGGER.info(
                    "[dropzone-follow] {} CompanionSitWhenOrderedToGoal.canUse() -> true - isOrderedToSit={} owner={}",
                    this.companion.getUUID(), this.companion.isOrderedToSit(), owner != null ? owner.getName().getString() : "null");
        }
        return canUse;
    }
}
