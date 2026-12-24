package com.dorosz.dropzone.client.healthbar;

import com.dorosz.dropzone.entity.StaminaStrip;

public final class HealthBarVisibility {
    public static final long LINGER_MS = 5000L;
    public static final long FADE_IN_MS = 150L;
    public static final long FADE_OUT_MS = 400L;
    public static final float STAYS_AT_OR_BELOW_FRACTION = 0.5F;
    public static final long GHOST_HOLD_MS = 450L;
    public static final float GHOST_DRAIN_PER_SECOND = 0.4F;

    private static final float DAMAGE_EPSILON = 0.001F;
    private static final long NEVER = Long.MIN_VALUE;

    private float lastHealth = Float.NaN;
    private float lastFraction = Float.NaN;
    private long lingerUntilMs = NEVER;
    private long ghostHoldUntilMs = NEVER;
    private long lastUpdateMs = NEVER;
    private float alpha;
    private float fraction;
    private float ghostFraction = Float.NaN;
    private float shownAlpha;
    private float nameTagLift;
    private long lastStaminaUpdateMs = NEVER;
    private float staminaAlpha;
    private float staminaFraction;

    public void update(long nowMs, float health, float maxHealth, boolean engaged, HealthBarDisplay mode, boolean suppressed) {
        long elapsedMs = this.lastUpdateMs == NEVER ? 0L : Math.max(0L, nowMs - this.lastUpdateMs);
        this.fraction = maxHealth <= 0.0F ? 0.0F : Math.max(0.0F, Math.min(1.0F, health / maxHealth));
        boolean tookDamage = !Float.isNaN(this.lastHealth) && health < this.lastHealth - DAMAGE_EPSILON;
        if (engaged || tookDamage) {
            this.lingerUntilMs = nowMs + LINGER_MS;
        }
        this.updateGhost(nowMs, elapsedMs, tookDamage);
        this.advanceAlpha(elapsedMs, this.isWanted(nowMs, health, mode, suppressed));
        this.lastHealth = health;
        this.lastFraction = this.fraction;
        this.lastUpdateMs = nowMs;
    }

    public void updateStamina(long nowMs, int staminaPercent) {
        long elapsedMs = this.lastStaminaUpdateMs == NEVER ? 0L : Math.max(0L, nowMs - this.lastStaminaUpdateMs);
        if (StaminaStrip.isAStaminaReading(staminaPercent)) {
            this.staminaFraction = StaminaStrip.fractionOf(staminaPercent);
        }
        if (StaminaStrip.hasSomethingToShow(staminaPercent)) {
            this.staminaAlpha = Math.min(1.0F, this.staminaAlpha + (float) elapsedMs / FADE_IN_MS);
        } else {
            this.staminaAlpha = Math.max(0.0F, this.staminaAlpha - (float) elapsedMs / FADE_OUT_MS);
        }
        this.lastStaminaUpdateMs = nowMs;
    }

    public float staminaAlpha() {
        return this.staminaAlpha;
    }

    public float staminaFraction() {
        return this.staminaFraction;
    }

    public float alpha() {
        return this.alpha;
    }

    public float fraction() {
        return this.fraction;
    }

    public float ghostFraction() {
        return Float.isNaN(this.ghostFraction) ? this.fraction : this.ghostFraction;
    }

    public void show(float shownAlpha, float nameTagLift) {
        this.shownAlpha = shownAlpha;
        this.nameTagLift = nameTagLift;
    }

    public void clearNameTagLift() {
        this.nameTagLift = 0.0F;
    }

    public float shownAlpha() {
        return this.shownAlpha;
    }

    public float nameTagLift() {
        return this.nameTagLift;
    }

    private boolean isWanted(long nowMs, float health, HealthBarDisplay mode, boolean suppressed) {
        if (suppressed || health <= 0.0F) {
            return false;
        }
        return switch (mode) {
            case OFF -> false;
            case ALWAYS -> true;
            case WHEN_FIGHTING -> nowMs < this.lingerUntilMs || this.fraction <= STAYS_AT_OR_BELOW_FRACTION;
        };
    }

    private void updateGhost(long nowMs, long elapsedMs, boolean tookDamage) {
        if (Float.isNaN(this.ghostFraction)) {
            this.ghostFraction = this.fraction;
        }
        if (tookDamage) {
            this.ghostFraction = Math.max(this.ghostFraction, this.lastFraction);
            this.ghostHoldUntilMs = nowMs + GHOST_HOLD_MS;
        }
        if (this.fraction >= this.ghostFraction) {
            this.ghostFraction = this.fraction;
        } else if (nowMs >= this.ghostHoldUntilMs) {
            this.ghostFraction = Math.max(this.fraction, this.ghostFraction - GHOST_DRAIN_PER_SECOND * elapsedMs / 1000.0F);
        }
    }

    private void advanceAlpha(long elapsedMs, boolean wanted) {
        if (wanted) {
            this.alpha = Math.min(1.0F, this.alpha + (float) elapsedMs / FADE_IN_MS);
        } else {
            this.alpha = Math.max(0.0F, this.alpha - (float) elapsedMs / FADE_OUT_MS);
        }
    }
}
