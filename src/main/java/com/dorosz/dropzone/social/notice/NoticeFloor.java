package com.dorosz.dropzone.social.notice;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class NoticeFloor {
    public static final long WINDOW_TICKS = 400L;

    private static final Map<UUID, Long> LAST_SPOKEN_TICK = new ConcurrentHashMap<>();

    private NoticeFloor() {}

    public static boolean tryClaim(UUID playerId, long now) {
        boolean[] claimed = new boolean[1];
        LAST_SPOKEN_TICK.compute(playerId, (id, last) -> {
            if (last != null && now >= last && now - last < WINDOW_TICKS) {
                return last;
            }
            claimed[0] = true;
            return now;
        });
        return claimed[0];
    }

    public static boolean isClear(UUID playerId, long now) {
        Long last = LAST_SPOKEN_TICK.get(playerId);
        return last == null || now < last || now - last >= WINDOW_TICKS;
    }

    public static void clear(UUID playerId) {
        LAST_SPOKEN_TICK.remove(playerId);
    }

    public static void clearAll() {
        LAST_SPOKEN_TICK.clear();
    }
}
