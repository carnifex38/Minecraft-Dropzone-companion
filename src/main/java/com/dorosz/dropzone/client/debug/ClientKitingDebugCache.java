package com.dorosz.dropzone.client.debug;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.dorosz.dropzone.network.CompanionKitingDebugPayload;

import net.minecraft.Util;

public final class ClientKitingDebugCache {
    private ClientKitingDebugCache() {}

    private static final long TIMEOUT_MS = 1000L;

    private record Entry(CompanionKitingDebugPayload picture, long receivedAtMs) {}

    private static final Map<Integer, Entry> PICTURES = new ConcurrentHashMap<>();

    public static void handle(CompanionKitingDebugPayload payload) {
        PICTURES.put(payload.entityId(), new Entry(payload, Util.getMillis()));
    }

    public static void clear(int entityId) {
        PICTURES.remove(entityId);
    }

    public static void clearAll() {
        PICTURES.clear();
    }

    public static void forEachActive(Consumer<CompanionKitingDebugPayload> consumer) {
        long now = Util.getMillis();
        PICTURES.entrySet().removeIf(e -> now - e.getValue().receivedAtMs() > TIMEOUT_MS);
        for (Entry entry : PICTURES.values()) {
            consumer.accept(entry.picture());
        }
    }
}
