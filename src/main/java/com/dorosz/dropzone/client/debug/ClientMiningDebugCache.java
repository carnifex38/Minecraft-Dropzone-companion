package com.dorosz.dropzone.client.debug;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.network.CompanionMiningDebugClearPayload;
import com.dorosz.dropzone.network.CompanionMiningDebugPayload;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;

public final class ClientMiningDebugCache {
    private ClientMiningDebugCache() {}

    private static final long TIMEOUT_MS = 5000L;

    private record Entry(BlockPos targetPos, boolean stuck, long receivedAtMs) {}

    private static final Map<Integer, Entry> TARGETS = new ConcurrentHashMap<>();

    public static void handle(CompanionMiningDebugPayload payload) {
        TARGETS.put(payload.entityId(), new Entry(payload.targetPos(), payload.stuck(), Util.getMillis()));
    }

    public static void clear(int entityId) {
        if (entityId == CompanionMiningDebugClearPayload.ALL_ENTITIES) {
            TARGETS.clear();
        } else {
            TARGETS.remove(entityId);
        }
    }

    public static void clearAll() {
        TARGETS.clear();
    }

    public static void forEachActive(java.util.function.BiConsumer<BlockPos, Boolean> consumer) {
        long now = Util.getMillis();
        TARGETS.entrySet().removeIf(e -> now - e.getValue().receivedAtMs() > TIMEOUT_MS);
        for (Entry entry : TARGETS.values()) {
            consumer.accept(entry.targetPos(), entry.stuck());
        }
    }
}
