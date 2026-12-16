package com.dorosz.dropzone.ai.work;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

import net.minecraft.Util;

public final class RecentFailures<K> {
    public static final long DEFAULT_EXPIRY_MS = 15_000L;

    private final long expiryMs;
    private final LongSupplier clock;
    private final Map<K, Long> expirations = new HashMap<>();

    public RecentFailures() {
        this(DEFAULT_EXPIRY_MS, Util::getMillis);
    }

    public RecentFailures(long expiryMs, LongSupplier clock) {
        this.expiryMs = expiryMs;
        this.clock = clock;
    }

    public void recordFailure(K key) {
        long now = this.clock.getAsLong();
        this.expirations.entrySet().removeIf(entry -> entry.getValue() <= now);
        this.expirations.put(key, now + this.expiryMs);
    }

    public boolean isRecentlyFailed(K key) {
        Long expiration = this.expirations.get(key);
        if (expiration == null) {
            return false;
        }
        if (expiration <= this.clock.getAsLong()) {
            this.expirations.remove(key);
            return false;
        }
        return true;
    }

    public void forgetWhere(Predicate<? super K> matches) {
        this.expirations.keySet().removeIf(matches);
    }

    public void clear() {
        this.expirations.clear();
    }
}
