package com.dorosz.dropzone.ai.mining;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;

public final class FailedTargetTracker {
    private static final long EXPIRY_MS = 15_000L;
    private static final long FAILURE_MEMORY_MS = 5 * 60_000L;
    private static final int PERMANENT_FAILURE_THRESHOLD = 3;
    private static final int FORGET_RADIUS_BLOCKS = 2;

    private record FailureRecord(int count, long expiresAt) {}

    private final LongSupplier clock;
    private final Map<Long, Long> expirations = new HashMap<>();
    private final Map<Long, FailureRecord> failureRecords = new HashMap<>();

    public FailedTargetTracker() {
        this(Util::getMillis);
    }

    FailedTargetTracker(LongSupplier clock) {
        this.clock = clock;
    }

    public void recordFailure(BlockPos pos) {
        long now = this.clock.getAsLong();
        this.expirations.entrySet().removeIf(entry -> entry.getValue() <= now);
        this.expirations.put(pos.asLong(), now + EXPIRY_MS);

        this.failureRecords.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
        FailureRecord existing = this.failureRecords.get(pos.asLong());
        int count = (existing == null ? 0 : existing.count()) + 1;
        this.failureRecords.put(pos.asLong(), new FailureRecord(count, now + FAILURE_MEMORY_MS));
    }

    public boolean isRecentlyFailed(BlockPos pos) {
        Long expiration = this.expirations.get(pos.asLong());
        if (expiration == null) {
            return false;
        }
        if (expiration <= this.clock.getAsLong()) {
            this.expirations.remove(pos.asLong());
            return false;
        }
        return true;
    }

    public boolean isPermanentlyFailed(BlockPos pos) {
        FailureRecord record = this.failureRecords.get(pos.asLong());
        if (record == null) {
            return false;
        }
        if (record.expiresAt() <= this.clock.getAsLong()) {
            this.failureRecords.remove(pos.asLong());
            return false;
        }
        return record.count() >= PERMANENT_FAILURE_THRESHOLD;
    }

    public void forgetAround(BlockPos opened) {
        this.expirations.keySet().removeIf(key -> isNear(key, opened));
        this.failureRecords.keySet().removeIf(key -> isNear(key, opened));
    }

    private static boolean isNear(long key, BlockPos center) {
        return Math.abs(BlockPos.getX(key) - center.getX()) <= FORGET_RADIUS_BLOCKS
                && Math.abs(BlockPos.getY(key) - center.getY()) <= FORGET_RADIUS_BLOCKS
                && Math.abs(BlockPos.getZ(key) - center.getZ()) <= FORGET_RADIUS_BLOCKS;
    }

    public void clear() {
        this.expirations.clear();
        this.failureRecords.clear();
    }
}
