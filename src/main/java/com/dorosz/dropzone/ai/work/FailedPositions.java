package com.dorosz.dropzone.ai.work;

import java.util.function.LongPredicate;
import java.util.function.LongSupplier;

import net.minecraft.core.BlockPos;

public final class FailedPositions {
    private final RecentFailures<Long> recent;

    public FailedPositions() {
        this.recent = new RecentFailures<>();
    }

    public FailedPositions(LongSupplier clock) {
        this.recent = new RecentFailures<>(RecentFailures.DEFAULT_EXPIRY_MS, clock);
    }

    public void recordFailure(BlockPos pos) {
        this.recent.recordFailure(pos.asLong());
    }

    public boolean isRecentlyFailed(BlockPos pos) {
        return this.recent.isRecentlyFailed(pos.asLong());
    }

    public void forgetWhere(LongPredicate packedPositionMatches) {
        this.recent.forgetWhere(packedPositionMatches::test);
    }

    public void clear() {
        this.recent.clear();
    }
}
