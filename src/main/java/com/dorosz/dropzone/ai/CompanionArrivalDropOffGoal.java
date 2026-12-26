package com.dorosz.dropzone.ai;

import java.util.EnumSet;
import java.util.List;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.homebase.OpenChestHolder;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionArrivalDropOffGoal extends Goal implements OpenChestHolder {
    private static final int TRIP_TIMEOUT_TICKS = 600;

    private final CompanionEntity companion;
    private final ChestVisit visit;
    private int tripTicks;

    public CompanionArrivalDropOffGoal(CompanionEntity companion) {
        this(companion, new ChestVisit());
    }

    public CompanionArrivalDropOffGoal(CompanionEntity companion, ChestVisit visit) {
        this.companion = companion;
        this.visit = visit;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!this.companion.isArrivalDropOffPending() || !(this.companion.level() instanceof ServerLevel level)) {
            return false;
        }
        if (!ArrivalDropOff.isHomeAndFree(this.companion)) {
            return false;
        }
        if (this.companion.isWorkJobRunning()) {
            this.companion.clearArrivalDropOffPending();
            return false;
        }
        if (!ArrivalDropOff.isInsideHomeRadius(this.companion)) {
            return false;
        }
        this.companion.clearArrivalDropOffPending();
        List<BlockPos> route = ArrivalDropOff.route(this.companion, level);
        if (route.isEmpty()) {
            return false;
        }
        this.visit.beginRoute(route);
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return (this.visit.hasRoute() || this.visit.isOpen()) && ArrivalDropOff.isHomeAndFree(this.companion);
    }

    @Override
    public void start() {
        this.tripTicks = 0;
    }

    @Override
    public void tick() {
        this.tripTicks++;
        ChestTripController.tick(this.companion, this.tripTicks, TRIP_TIMEOUT_TICKS, this.visit, chest -> ArrivalDropOff.deposit(this.companion, chest));
    }

    @Override
    public void stop() {
        this.closeOpenChests();
    }

    @Override
    public void closeOpenChests() {
        ChestTripController.abandon(this.companion, this.visit);
    }
}
