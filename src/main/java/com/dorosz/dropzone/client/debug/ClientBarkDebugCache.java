package com.dorosz.dropzone.client.debug;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.network.CompanionBarkDebugPayload;

import net.minecraft.Util;

public final class ClientBarkDebugCache {
    private ClientBarkDebugCache() {}

    private static final long TIMEOUT_MS = 3000L;

    private record Entry(int secondsUntilReady, int chattinessPercent, long receivedAtMs) {}

    private static final Map<Integer, Entry> ENTRIES = new ConcurrentHashMap<>();

    public static void handle(CompanionBarkDebugPayload payload) {
        ENTRIES.put(payload.entityId(), new Entry(payload.secondsUntilReady(), payload.chattinessPercent(), Util.getMillis()));
    }

    public interface Visitor {
        void accept(int entityId, int secondsUntilReady, int chattinessPercent);
    }

    public static void forEachActive(Visitor visitor) {
        long now = Util.getMillis();
        ENTRIES.entrySet().removeIf(e -> now - e.getValue().receivedAtMs() > TIMEOUT_MS);
        for (Map.Entry<Integer, Entry> entry : ENTRIES.entrySet()) {
            visitor.accept(entry.getKey(), entry.getValue().secondsUntilReady(), entry.getValue().chattinessPercent());
        }
    }
}
