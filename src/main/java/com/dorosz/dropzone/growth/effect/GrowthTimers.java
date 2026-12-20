package com.dorosz.dropzone.growth.effect;

import java.util.Arrays;

public final class GrowthTimers {
    private static final int REMEMBERED_TARGETS = 16;
    private static final int NO_TARGET = Integer.MIN_VALUE;

    private long[] windowOpenUntil = new long[0];
    private long[] windowReadyAt = new long[0];
    private long[] recentHitTicks = new long[0];
    private int recentHitCursor;
    private long streakUntil;
    private int stackCount;
    private long stacksUntil;
    private long surviveReadyAt;
    private int regenProgressTicks;
    private final int[] hitTargets = new int[REMEMBERED_TARGETS];
    private int hitTargetCursor;

    public GrowthTimers() {
        Arrays.fill(this.hitTargets, NO_TARGET);
    }

    public void adaptTo(ActiveGrowth active) {
        if (this.windowOpenUntil.length != active.windows().length) {
            this.windowOpenUntil = Arrays.copyOf(this.windowOpenUntil, active.windows().length);
            this.windowReadyAt = Arrays.copyOf(this.windowReadyAt, active.windows().length);
        }
        int hitsNeeded = active.streak() == null ? 0 : active.streak().hits();
        if (this.recentHitTicks.length != hitsNeeded) {
            this.recentHitTicks = new long[hitsNeeded];
            Arrays.fill(this.recentHitTicks, Long.MIN_VALUE);
            this.recentHitCursor = 0;
            this.streakUntil = 0L;
        }
    }

    public boolean isWindowOpen(int slot, long now) {
        return slot == ActiveGrowth.NO_WINDOW || slot < this.windowOpenUntil.length && now < this.windowOpenUntil[slot];
    }

    public boolean isWindowReady(int slot, long now) {
        return now >= this.windowOpenUntil[slot] && now >= this.windowReadyAt[slot];
    }

    public void openWindow(int slot, ActiveGrowth.WindowSpec spec, long now) {
        this.windowOpenUntil[slot] = now + spec.durationTicks();
        this.windowReadyAt[slot] = now + spec.durationTicks() + spec.cooldownTicks();
    }

    public void closeWindow(int slot) {
        this.windowOpenUntil[slot] = 0L;
    }

    public void recordLandedHit(ActiveGrowth.StreakSpec spec, long now) {
        if (this.recentHitTicks.length != spec.hits()) {
            return;
        }
        this.recentHitTicks[this.recentHitCursor] = now;
        this.recentHitCursor = (this.recentHitCursor + 1) % this.recentHitTicks.length;
        for (long hitTick : this.recentHitTicks) {
            if (hitTick == Long.MIN_VALUE || now - hitTick > spec.windowTicks()) {
                return;
            }
        }
        this.streakUntil = now + spec.durationTicks();
    }

    public double streakBonus(ActiveGrowth.StreakSpec spec, long now) {
        return now < this.streakUntil ? spec.bonus() : 0.0D;
    }

    public void recordKill(ActiveGrowth.StackSpec spec, long now) {
        int current = now < this.stacksUntil ? this.stackCount : 0;
        this.stackCount = Math.min(spec.maxStacks(), current + 1);
        this.stacksUntil = now + spec.durationTicks();
    }

    public double stackBonus(ActiveGrowth.StackSpec spec, long now) {
        return now < this.stacksUntil ? spec.bonus() * Math.min(this.stackCount, spec.maxStacks()) : 0.0D;
    }

    public int activeStacks(long now) {
        return now < this.stacksUntil ? this.stackCount : 0;
    }

    public boolean isSurviveReady(long now) {
        return now >= this.surviveReadyAt;
    }

    public void recordSurvived(ActiveGrowth.SurviveSpec spec, long now) {
        this.surviveReadyAt = now + spec.cooldownTicks();
    }

    public boolean hasHit(int targetId) {
        for (int remembered : this.hitTargets) {
            if (remembered == targetId) {
                return true;
            }
        }
        return false;
    }

    public void rememberHit(int targetId) {
        if (this.hasHit(targetId)) {
            return;
        }
        this.hitTargets[this.hitTargetCursor] = targetId;
        this.hitTargetCursor = (this.hitTargetCursor + 1) % REMEMBERED_TARGETS;
    }

    public double advanceRegen(ActiveGrowth.RegenSpec spec, int elapsedTicks) {
        this.regenProgressTicks += elapsedTicks;
        if (this.regenProgressTicks < spec.intervalTicks()) {
            return 0.0D;
        }
        int intervals = this.regenProgressTicks / spec.intervalTicks();
        this.regenProgressTicks %= spec.intervalTicks();
        return intervals * spec.healthPerInterval();
    }
}
