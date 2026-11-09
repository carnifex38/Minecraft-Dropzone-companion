package com.dorosz.dropzone.ai.mining;

public final class ScanBackoff {
    private Object blockedKey;
    private long retryAtTick;

    public boolean isWaiting(Object key, long now) {
        return this.blockedKey != null && this.blockedKey.equals(key) && now < this.retryAtTick;
    }

    public boolean blockUntil(Object key, long retryAtTick) {
        boolean startsNewStreak = !key.equals(this.blockedKey);
        this.blockedKey = key;
        this.retryAtTick = retryAtTick;
        return startsNewStreak;
    }

    public void clear() {
        this.blockedKey = null;
    }
}
