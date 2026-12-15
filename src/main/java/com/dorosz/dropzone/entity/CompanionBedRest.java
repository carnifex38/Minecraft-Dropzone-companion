package com.dorosz.dropzone.entity;

import com.dorosz.dropzone.ai.food.FoodRestock;

import net.minecraft.world.entity.LivingEntity;

public final class CompanionBedRest {
    private final CompanionEntity companion;
    private int ticksUntilReview = BedRestPolicy.REVIEW_INTERVAL_TICKS;
    private int calmTicks;
    private int regenProgressTicks;
    private boolean requested;
    private boolean recovering;

    public CompanionBedRest(CompanionEntity companion) {
        this.companion = companion;
    }

    public boolean isRequested() {
        return this.requested;
    }

    public boolean isRecovering() {
        return this.recovering;
    }

    public int calmTicks() {
        return this.calmTicks;
    }

    public void tick() {
        this.regenerateWhileSleeping();
        if (--this.ticksUntilReview > 0) {
            return;
        }
        this.ticksUntilReview = BedRestPolicy.REVIEW_INTERVAL_TICKS;
        this.review();
    }

    public void cancel() {
        this.requested = false;
        this.calmTicks = 0;
    }

    public void onWoke() {
        this.cancel();
    }

    private void regenerateWhileSleeping() {
        boolean lyingAndWounded = this.companion.isSleeping() && this.companion.getHealth() < this.companion.getMaxHealth();
        if (lyingAndWounded && BedRestPolicy.completesAnInterval(this.regenProgressTicks)) {
            this.companion.heal(BedRestPolicy.HEAL_PER_INTERVAL);
        }
        this.regenProgressTicks = BedRestPolicy.regenProgressAfterATick(this.regenProgressTicks, lyingAndWounded);
    }

    private void review() {
        this.recovering = BedRestPolicy.isRecovering(this.recovering, this.companion.getHealth(), this.companion.getMaxHealth());
        if (!this.recovering) {
            this.cancel();
            return;
        }
        boolean canRecover = BedRestPolicy.canRecoverInBed(this.situation());
        this.calmTicks = BedRestPolicy.calmTicksAfterReview(this.calmTicks, canRecover);
        if (!canRecover) {
            this.requested = false;
            return;
        }
        if (this.requested || !BedRestPolicy.isIdleLongEnough(this.calmTicks)) {
            return;
        }
        if (FoodRestock.kitchenCouldFeed(this.companion)) {
            this.calmTicks = BedRestPolicy.calmTicksWhenAKitchenCouldFeedHer();
            return;
        }
        this.requested = true;
        this.companion.debugCombatLog("companion bedRest: wounded ({}/{}), nothing to eat and calm for {} ticks, going to bed to recover",
                this.companion.getHealth(), this.companion.getMaxHealth(), this.calmTicks);
    }

    private BedRestPolicy.Situation situation() {
        CompanionEntity companion = this.companion;
        LivingEntity target = companion.getTarget();
        return new BedRestPolicy.Situation(
                companion.getMode() == CompanionMode.HOME
                        && companion.getHomePos().isPresent()
                        && !CompanionSleep.isNight(companion.level()),
                (target == null || !target.isAlive()) && companion.getLastHurtByMob() == null,
                !companion.isWorkJobRunning() && !companion.isDismissalRequested(),
                companion.attention().viewer() == null,
                companion.findBestHealingItemSlot() < 0
        );
    }
}
