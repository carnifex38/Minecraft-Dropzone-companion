package com.dorosz.dropzone.ai.pathfinding;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;

public class JumpFailureTracker {
    private static final long EXPIRY_MS = 15_000L;

    private final ExpiringDirectedEdgeSet failures;

    public JumpFailureTracker() {
        this.failures = new ExpiringDirectedEdgeSet(Util::getMillis, EXPIRY_MS);
    }

    public void recordFailure(BlockPos from, BlockPos to) {
        this.failures.add(from.asLong(), to.asLong());
    }

    public boolean isRecentlyFailed(BlockPos from, BlockPos to) {
        return this.failures.contains(from.asLong(), to.asLong());
    }
}
