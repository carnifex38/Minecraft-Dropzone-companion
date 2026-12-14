package com.dorosz.dropzone.ai.combat;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.phys.Vec3;

public final class CompanionSwingFootwork {

    private static final long REMEMBERED_FOR_TICKS = 40L;

    @Nullable
    private Vec3 heading;
    private float intensity;
    private long rememberedAtTick;

    public void remember(Vec3 backOffHeading, float backOffIntensity, long gameTime) {
        this.heading = backOffHeading;
        this.intensity = backOffIntensity;
        this.rememberedAtTick = gameTime;
    }

    public void forget() {
        this.heading = null;
    }

    public boolean isRemembering(long gameTime) {
        return this.heading != null && gameTime - this.rememberedAtTick <= REMEMBERED_FOR_TICKS;
    }

    public void continueWhileSwinging(CompanionEntity companion) {
        if (!this.isRemembering(companion.level().getGameTime())) {
            this.forget();
            return;
        }
        CompanionSteering.backOff(companion, this.heading, this.intensity);
        companion.getMoveControl().tick();
    }
}
