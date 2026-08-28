package com.dorosz.dropzone.ai.pathfinding;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;

public class JumpFailureTracker {
    private static final long EXPIRY_MS = 15_000L;

    private final Map<Long, Long> failedUntil = new HashMap<>();

    public void recordFailure(BlockPos from, BlockPos to) {
        this.failedUntil.put(key(from, to), System.currentTimeMillis() + EXPIRY_MS);
    }

    public boolean isRecentlyFailed(BlockPos from, BlockPos to) {
        Long expiry = this.failedUntil.get(key(from, to));
        return expiry != null && expiry > System.currentTimeMillis();
    }

    private static long key(BlockPos from, BlockPos to) {
        return BlockPos.asLong(from.getX(), from.getY(), from.getZ()) * 31L + BlockPos.asLong(to.getX(), to.getY(), to.getZ());
    }
}
