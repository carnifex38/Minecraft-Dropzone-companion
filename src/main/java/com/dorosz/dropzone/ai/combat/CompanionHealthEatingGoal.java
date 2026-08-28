package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionHealthEatingGoal extends Goal {
    private static final float HEALTH_THRESHOLD_FRACTION = 0.5F;

    private static final long COOLDOWN_TICKS = 20L;

    private final CompanionEntity companion;
    private final CompanionHealingConsumption consumption;
    private long lastCheck;

    private boolean healingBoutActive;

    public CompanionHealthEatingGoal(CompanionEntity companion) {
        this.companion = companion;
        this.consumption = new CompanionHealingConsumption(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastCheck < COOLDOWN_TICKS) {
            return false;
        }
        this.lastCheck = time;

        if (this.companion.getHealth() >= this.companion.getMaxHealth()) {

            this.healingBoutActive = false;
            return false;
        }
        if (!this.healingBoutActive
                && this.companion.getHealth() >= this.companion.getMaxHealth() * HEALTH_THRESHOLD_FRACTION) {

            return false;
        }

        if (this.companion.isWellFed()) {
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] healthEating blocked: still well-fed, already regenerating");
            }
            return false;
        }
        if (this.companion.getTarget() != null) {
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] healthEating blocked: has target {}", this.companion.getTarget());
            }
            return false;
        }

        int slot = this.companion.findBestHealingItemSlot();
        if (slot < 0) {
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] healthEating blocked: no usable food/potion found in hotbar (health={}/{})",
                        this.companion.getHealth(), this.companion.getMaxHealth());
            }
            return false;
        }
        this.healingBoutActive = true;
        return true;
    }

    @Override
    public void start() {
        this.consumption.tryStart();
    }

    @Override
    public void tick() {
        this.consumption.tick();
    }

    @Override
    public boolean canContinueToUse() {
        return this.consumption.isActive();
    }

    @Override
    public boolean isInterruptable() {
        return !this.consumption.isActive();
    }

    @Override
    public void stop() {

        this.consumption.cancel();
    }
}
