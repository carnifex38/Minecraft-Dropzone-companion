package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.world.entity.ai.goal.Goal;

public class CompanionHealthEatingGoal extends Goal {
    private static final float FIELD_START_FRACTION = 0.5F;
    private static final float HOME_START_FRACTION = 0.75F;

    private static final long COOLDOWN_TICKS = 20L;

    private final CompanionEntity companion;
    private final CompanionHealingConsumption consumption;
    private long lastCheck;

    private boolean healingBoutActive;

    public CompanionHealthEatingGoal(CompanionEntity companion) {
        this.companion = companion;
        this.consumption = new CompanionHealingConsumption(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    public static float startFraction(CompanionEntity companion) {
        return companion.getMode() == CompanionMode.HOME ? HOME_START_FRACTION : FIELD_START_FRACTION;
    }

    public static boolean wantsToStartHealing(CompanionEntity companion) {
        return companion.getHealth() < companion.getMaxHealth() * startFraction(companion)
                && !companion.isWellFed()
                && companion.getTarget() == null
                && companion.findBestHealingItemSlot() >= 0;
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
                && this.companion.getHealth() >= this.companion.getMaxHealth() * startFraction(this.companion)) {

            return false;
        }

        if (this.companion.isWellFed()) {
            this.companion.debugCombatLog("healthEating blocked: still well-fed, already regenerating");
            return false;
        }
        if (this.companion.getTarget() != null) {
            this.companion.debugCombatLog("healthEating blocked: has target {}", this.companion.getTarget());
            return false;
        }

        int slot = this.companion.findBestHealingItemSlot();
        if (slot < 0) {
            this.companion.debugCombatLog("healthEating blocked: no usable food/potion found in hotbar (health={}/{})",
                    this.companion.getHealth(), this.companion.getMaxHealth());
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
