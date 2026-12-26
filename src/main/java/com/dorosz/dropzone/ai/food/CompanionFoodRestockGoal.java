package com.dorosz.dropzone.ai.food;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.homebase.OpenChestHolder;
import com.dorosz.dropzone.worksite.FoodListEntry;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionFoodRestockGoal extends Goal implements OpenChestHolder {
    private static final long CHECK_INTERVAL_TICKS = 40L;
    private static final int TRIP_TIMEOUT_TICKS = 600;

    private final CompanionEntity companion;
    private final ChestVisit visit = new ChestVisit();
    private long lastCheck = Long.MIN_VALUE;
    private int tripTicks;
    private Set<FoodListEntry> keptFood = Set.of();

    public CompanionFoodRestockGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return false;
        }
        long time = level.getGameTime();
        if (this.lastCheck != Long.MIN_VALUE && time - this.lastCheck < CHECK_INTERVAL_TICKS) {
            return false;
        }
        this.lastCheck = time;
        if (!FoodRestock.wantsRestock(this.companion) || ChestTripController.isOnCooldown(level, this.companion.lastFoodRestockAttemptTick())) {
            return false;
        }
        Optional<FoodRestock.FoodChest> chest = FoodRestock.beginRoute(this.companion, level, this.visit);
        if (chest.isPresent()) {
            this.keptFood = chest.get().keptFood();
            return true;
        }
        this.companion.markFoodRestockAttempt(time);
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return (this.visit.hasRoute() || this.visit.isOpen()) && FoodRestock.isHomeAndFree(this.companion);
    }

    @Override
    public void start() {
        this.tripTicks = 0;
    }

    @Override
    public void tick() {
        this.tripTicks++;
        ChestTripController.tick(
                this.companion, this.tripTicks, TRIP_TIMEOUT_TICKS, this.visit, chest -> FoodRestock.withdraw(this.companion, chest, this.keptFood)
        );
    }

    @Override
    public void stop() {
        this.closeOpenChests();
        this.companion.markFoodRestockAttempt(this.companion.level().getGameTime());
    }

    @Override
    public void closeOpenChests() {
        ChestTripController.abandon(this.companion, this.visit);
    }
}
