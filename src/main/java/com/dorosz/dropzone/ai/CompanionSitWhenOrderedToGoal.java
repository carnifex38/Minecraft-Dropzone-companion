package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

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
        boolean canUse = this.companion.getMode() != CompanionMode.HOME && super.canUse() && this.companion.shouldKeepSittingAtPost();
        if (canUse && DebugSettings.hasPathDebugViewers()) {
            LivingEntity owner = this.companion.getOwner();
            Dropzone.LOGGER.info(
                    "[dropzone-follow] {} CompanionSitWhenOrderedToGoal.canUse() -> true - isOrderedToSit={} post={} owner={}",
                    this.companion.getUUID(), this.companion.isOrderedToSit(), this.companion.getStayPost().orElse(null),
                    owner != null ? owner.getName().getString() : "null");
        }
        return canUse;
    }

    @Override
    public boolean canContinueToUse() {
        return (super.canContinueToUse() || this.waitsForAnAbsentOwner()) && this.companion.shouldKeepSittingAtPost();
    }

    private boolean waitsForAnAbsentOwner() {
        return this.companion.getMode() != CompanionMode.HOME && this.companion.isTame() && this.companion.getOwner() == null;
    }
}
