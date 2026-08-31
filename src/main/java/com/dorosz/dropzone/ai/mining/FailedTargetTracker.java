package com.dorosz.dropzone.ai.mining;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;

public final class FailedTargetTracker {
    private static final long EXPIRY_MS = 15_000L;

    /**
     * A position that fails this many times (roughly 5s approach timeout + 15s cooldown apart,
     * so ~60s of real attempts) is treated as permanently unreachable rather than retried forever -
     * most likely a genuine terrain limitation (no floor to stand on at that lateral offset, for
     * instance) rather than a transient hiccup. Without this, a single such position retries in an
     * endless loop and a Tunnel with one can never honestly report itself complete.
     */
    private static final int PERMANENT_FAILURE_THRESHOLD = 3;

    private final Map<Long, Long> expirations = new HashMap<>();
    private final Map<Long, Integer> failureCounts = new HashMap<>();
    private final Set<Long> permanentlyFailed = new HashSet<>();

    public void recordFailure(BlockPos pos) {
        long now = Util.getMillis();
        this.expirations.entrySet().removeIf(entry -> entry.getValue() <= now);
        this.expirations.put(pos.asLong(), now + EXPIRY_MS);
        if (this.failureCounts.merge(pos.asLong(), 1, Integer::sum) >= PERMANENT_FAILURE_THRESHOLD) {
            this.permanentlyFailed.add(pos.asLong());
        }
    }

    public boolean isRecentlyFailed(BlockPos pos) {
        Long expiration = this.expirations.get(pos.asLong());
        if (expiration == null) {
            return false;
        }
        if (expiration <= Util.getMillis()) {
            this.expirations.remove(pos.asLong());
            return false;
        }
        return true;
    }

    public boolean isPermanentlyFailed(BlockPos pos) {
        return this.permanentlyFailed.contains(pos.asLong());
    }

    public void clear() {
        this.expirations.clear();
        this.failureCounts.clear();
        this.permanentlyFailed.clear();
    }
}
