package com.dorosz.dropzone.ai.woodcutting;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;

public final class WoodCuttingFailedTargetTracker {
    private static final long EXPIRY_MS = 15_000L;

    private final Map<Long, Long> expirations = new HashMap<>();

    public void recordFailure(BlockPos pos) {
        long now = Util.getMillis();
        this.expirations.entrySet().removeIf(entry -> entry.getValue() <= now);
        this.expirations.put(pos.asLong(), now + EXPIRY_MS);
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

    public void clear() {
        this.expirations.clear();
    }
}
