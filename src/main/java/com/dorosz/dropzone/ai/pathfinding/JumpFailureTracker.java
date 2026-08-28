package com.dorosz.dropzone.ai.pathfinding;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;

public class JumpFailureTracker {
    private static final long EXPIRY_MS = 15_000L;

    private record JumpEdge(long from, long to) {}

    private final Map<JumpEdge, Long> failedUntil = new HashMap<>();

    public void recordFailure(BlockPos from, BlockPos to) {
        long now = Util.getMillis();
        this.failedUntil.entrySet().removeIf(entry -> entry.getValue() <= now);
        this.failedUntil.put(key(from, to), now + EXPIRY_MS);
    }

    public boolean isRecentlyFailed(BlockPos from, BlockPos to) {
        JumpEdge edge = key(from, to);
        Long expiry = this.failedUntil.get(edge);
        if (expiry == null) {
            return false;
        }
        if (expiry <= Util.getMillis()) {
            this.failedUntil.remove(edge);
            return false;
        }
        return true;
    }

    private static JumpEdge key(BlockPos from, BlockPos to) {
        return new JumpEdge(from.asLong(), to.asLong());
    }
}
