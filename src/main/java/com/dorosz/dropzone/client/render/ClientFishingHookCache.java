package com.dorosz.dropzone.client.render;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.network.CompanionFishingHookPayload;

import net.minecraft.Util;
import net.minecraft.world.phys.Vec3;

public final class ClientFishingHookCache {
    private ClientFishingHookCache() {}

    private static final long TIMEOUT_MS = 2000L;

    private record Entry(Vec3 pos, long receivedAtMs) {}

    private static final Map<Integer, Entry> HOOKS = new ConcurrentHashMap<>();

    public static void handle(CompanionFishingHookPayload payload) {
        HOOKS.put(payload.entityId(), new Entry(new Vec3(payload.x(), payload.y(), payload.z()), Util.getMillis()));
    }

    public static void clear(int entityId) {
        HOOKS.remove(entityId);
    }

    public static boolean hasALineOut(int entityId) {
        Entry entry = HOOKS.get(entityId);
        return entry != null && Util.getMillis() - entry.receivedAtMs() <= TIMEOUT_MS;
    }

    public static void forEachActive(java.util.function.BiConsumer<Integer, Vec3> consumer) {
        long now = Util.getMillis();
        HOOKS.entrySet().removeIf(e -> now - e.getValue().receivedAtMs() > TIMEOUT_MS);
        for (Map.Entry<Integer, Entry> entry : HOOKS.entrySet()) {
            consumer.accept(entry.getKey(), entry.getValue().pos());
        }
    }
}
