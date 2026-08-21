package com.dorosz.dropzone.ai.pathfinding;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;

/**
 * Remembers gap-jump edges (by takeoff+landing block position) that recently failed to land
 * near their intended target, so CompanionNodeEvaluator can avoid proposing the exact same
 * jump again immediately.
 *
 * Routing cost (JUMP_EXTRA_MALUS in CompanionNodeEvaluator) can only ever be a prediction of
 * whether a jump is a good idea - only actually attempting it tells us for sure whether it's
 * reliably landable from wherever the mob approaches it from. Without this, a jump that looks
 * fine on paper but isn't reliable in practice (marginal run-up room, an awkwardly-placed
 * ledge) gets recomputed and retried forever, since nothing else about the world changes
 * between attempts.
 */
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
