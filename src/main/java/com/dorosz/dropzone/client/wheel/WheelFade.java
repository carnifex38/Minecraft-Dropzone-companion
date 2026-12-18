package com.dorosz.dropzone.client.wheel;

public final class WheelFade {
    public static final long FADE_IN_MILLIS = 120L;
    public static final long FADE_OUT_MILLIS = 150L;
    public static final float MIN_VISIBLE_OPACITY = 8.0F / 255.0F;

    private float startOpacity;
    private float targetOpacity;
    private long startedAtMillis;

    public void fadeIn(long nowMillis) {
        this.retarget(1.0F, nowMillis);
    }

    public void fadeOut(long nowMillis) {
        this.retarget(0.0F, nowMillis);
    }

    public void fadeOutAfterHolding(long nowMillis, long holdMillis) {
        if (holdMillis <= 0L) {
            this.fadeOut(nowMillis);
            return;
        }
        this.startOpacity = 1.0F;
        this.targetOpacity = 0.0F;
        this.startedAtMillis = nowMillis + holdMillis;
    }

    public void hideAtOnce() {
        this.startOpacity = 0.0F;
        this.targetOpacity = 0.0F;
    }

    public float opacity(long nowMillis) {
        if (this.startOpacity == this.targetOpacity) {
            return this.targetOpacity;
        }
        boolean rising = this.targetOpacity > this.startOpacity;
        long fullFadeMillis = rising ? FADE_IN_MILLIS : FADE_OUT_MILLIS;
        float progress = Math.max(0.0F, (nowMillis - this.startedAtMillis) / (float) fullFadeMillis);
        return rising
                ? Math.min(this.targetOpacity, this.startOpacity + progress)
                : Math.max(this.targetOpacity, this.startOpacity - progress);
    }

    public static int withOpacity(int argb, float opacity) {
        int alpha = Math.round(((argb >>> 24) & 0xFF) * opacity);
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }

    public boolean isVisible(long nowMillis) {
        return this.opacity(nowMillis) >= MIN_VISIBLE_OPACITY;
    }

    private void retarget(float target, long nowMillis) {
        this.startOpacity = this.opacity(nowMillis);
        this.targetOpacity = target;
        this.startedAtMillis = nowMillis;
    }
}
