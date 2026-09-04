package com.dorosz.dropzone.ai.husbandry;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.Util;

public final class HusbandryFailedTargetTracker {
    private static final long EXPIRY_MS = 15_000L;

    private final Map<UUID, Long> expirations = new HashMap<>();

    public void recordFailure(UUID id) {
        long now = Util.getMillis();
        this.expirations.entrySet().removeIf(entry -> entry.getValue() <= now);
        this.expirations.put(id, now + EXPIRY_MS);
    }

    public boolean isRecentlyFailed(UUID id) {
        Long expiration = this.expirations.get(id);
        if (expiration == null) {
            return false;
        }
        if (expiration <= Util.getMillis()) {
            this.expirations.remove(id);
            return false;
        }
        return true;
    }

    public void clear() {
        this.expirations.clear();
    }
}
