package com.dorosz.dropzone.chat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class WorldQueryCooldown {
    public static final long COOLDOWN_TICKS = 600L;

    private static final Map<UUID, Long> LAST_SEARCH_TICK = new ConcurrentHashMap<>();

    private WorldQueryCooldown() {
    }

    public static boolean isReady(UUID playerId, long gameTime) {
        Long last = LAST_SEARCH_TICK.get(playerId);
        return last == null || gameTime < last || gameTime - last >= COOLDOWN_TICKS;
    }

    public static boolean tryConsume(UUID playerId, long gameTime) {
        if (!isReady(playerId, gameTime)) {
            return false;
        }
        LAST_SEARCH_TICK.put(playerId, gameTime);
        return true;
    }

    public static void clear(UUID playerId) {
        LAST_SEARCH_TICK.remove(playerId);
    }

    public static void clearAll() {
        LAST_SEARCH_TICK.clear();
    }
}
