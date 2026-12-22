package com.dorosz.dropzone.client.debug;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.network.CompanionPathDebugPayload;
import com.dorosz.dropzone.network.CompanionPathDebugClearPayload;

import net.minecraft.Util;
import net.minecraft.world.level.pathfinder.Path;

public final class ClientPathDebugCache {
    private ClientPathDebugCache() {}

    private static final long TIMEOUT_MS = 5000L;

    private record Entry(Path path, float maxNodeDistance, long receivedAtMs) {}

    @FunctionalInterface
    public interface Visitor {
        void visit(int entityId, Path path, float maxNodeDistance);
    }

    private static final Map<Integer, Entry> PATHS = new ConcurrentHashMap<>();

    public static void handle(CompanionPathDebugPayload payload) {
        PATHS.put(payload.entityId(), new Entry(payload.toPath(), payload.maxNodeDistance(), Util.getMillis()));
    }

    public static void clear(int entityId) {
        if (entityId == CompanionPathDebugClearPayload.ALL_ENTITIES) {
            PATHS.clear();
        } else {
            PATHS.remove(entityId);
        }
    }

    public static void clearAll() {
        PATHS.clear();
    }

    public static void forEachActive(Visitor visitor) {
        long now = Util.getMillis();
        PATHS.entrySet().removeIf(e -> now - e.getValue().receivedAtMs() > TIMEOUT_MS);
        for (Map.Entry<Integer, Entry> entry : PATHS.entrySet()) {
            visitor.visit(entry.getKey(), entry.getValue().path(), entry.getValue().maxNodeDistance());
        }
    }
}
