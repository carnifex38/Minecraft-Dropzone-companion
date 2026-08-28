package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionLanternGoal extends Goal {
    private static final long CHECK_INTERVAL_TICKS = 20L;

    private static final int DARK_THRESHOLD = 7;

    private static final long UNEQUIP_DELAY_TICKS = 900L;

    private final CompanionEntity companion;
    private long lastCheckTick;

    private long brightSinceTick = Long.MIN_VALUE;

    public CompanionLanternGoal(CompanionEntity companion) {
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastCheckTick < CHECK_INTERVAL_TICKS) {
            return false;
        }
        this.lastCheckTick = time;

        if (!this.companion.isLanternEnabled() || this.companion.isSleeping()) {

            this.brightSinceTick = Long.MIN_VALUE;
            this.companion.setLanternWanted(false);
            return false;
        }

        boolean dark = this.companion.level().getMaxLocalRawBrightness(this.companion.blockPosition()) <= DARK_THRESHOLD;
        if (dark) {
            this.brightSinceTick = Long.MIN_VALUE;
            this.companion.setLanternWanted(true);
        } else {
            if (this.brightSinceTick == Long.MIN_VALUE) {
                this.brightSinceTick = time;
            }
            if (time - this.brightSinceTick >= UNEQUIP_DELAY_TICKS) {
                this.companion.setLanternWanted(false);
            }

        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {

        return false;
    }
}
