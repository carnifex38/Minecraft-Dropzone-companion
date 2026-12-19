package com.dorosz.dropzone.social.conversation;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class OwnerActivity {
    public static final long BUCKET_TICKS = 600L;
    public static final int BUCKET_COUNT = 20;

    private static final Map<UUID, ActivityWindow> BLOCKS_BROKEN = new ConcurrentHashMap<>();

    private OwnerActivity() {}

    public static void recordBlockBroken(UUID owner, long now) {
        BLOCKS_BROKEN.computeIfAbsent(owner, id -> new ActivityWindow(BUCKET_TICKS, BUCKET_COUNT)).add(now);
    }

    public static int blocksBrokenRecently(UUID owner, long now) {
        ActivityWindow window = BLOCKS_BROKEN.get(owner);
        return window == null ? 0 : window.total(now);
    }

    public static void clear(UUID owner) {
        BLOCKS_BROKEN.remove(owner);
    }

    public static void clearAll() {
        BLOCKS_BROKEN.clear();
    }
}
