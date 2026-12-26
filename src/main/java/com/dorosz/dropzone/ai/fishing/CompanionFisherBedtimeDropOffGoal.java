package com.dorosz.dropzone.ai.fishing;

import java.util.EnumSet;
import java.util.function.ToLongFunction;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.CompanionSleep;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.homebase.OpenChestHolder;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionFisherBedtimeDropOffGoal extends Goal implements OpenChestHolder {
    private final CompanionEntity companion;
    private final ToLongFunction<ServerLevel> dayTime;
    private final ChestVisit visit = new ChestVisit();

    private long lastNightHandled = Long.MIN_VALUE;
    private int ticksElapsed;
    private boolean tripOver;

    public CompanionFisherBedtimeDropOffGoal(CompanionEntity companion) {
        this(companion, ServerLevel::getDayTime);
    }

    public CompanionFisherBedtimeDropOffGoal(CompanionEntity companion, ToLongFunction<ServerLevel> dayTime) {
        this.companion = companion;
        this.dayTime = dayTime;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.companion.getMode() != CompanionMode.HOME || !(this.companion.level() instanceof ServerLevel level)) {
            return false;
        }
        long time = this.dayTime.applyAsLong(level);
        if (!CompanionSleep.isNightAt(time)) {
            return false;
        }
        if (this.companion.getFishingState().caughtSinceDropOff() <= 0 || this.companion.isSleeping() || this.companion.sleep().claimedBed() != null) {
            return false;
        }
        long night = time / CompanionSleep.DAY_LENGTH_TICKS;
        if (night == this.lastNightHandled) {
            return false;
        }
        this.lastNightHandled = night;
        return CompanionFishingController.catchStillHeld(this.companion) > 0 && CompanionBreakController.hasDepositWork(this.companion);
    }

    @Override
    public boolean canContinueToUse() {
        return !this.tripOver && this.companion.getMode() == CompanionMode.HOME && !this.companion.isSleeping();
    }

    @Override
    public void start() {
        this.ticksElapsed = 0;
        this.tripOver = false;
        Dropzone.LOGGER.info("[dropzone-fishing] {} is taking its catch to the site chest before bed", this.companion.getUUID());
        CompanionBreakController.beginDepositTrip(this.companion, this.visit);
    }

    @Override
    public void tick() {
        this.ticksElapsed++;
        if (CompanionBreakController.tickDepositTrip(this.companion, this.ticksElapsed, this.visit)) {
            this.tripOver = true;
        }
    }

    @Override
    public void stop() {
        this.closeOpenChests();
        CompanionFishingController.catchStillHeld(this.companion);
    }

    @Override
    public void closeOpenChests() {
        ChestTripController.abandon(this.companion, this.visit);
    }
}
