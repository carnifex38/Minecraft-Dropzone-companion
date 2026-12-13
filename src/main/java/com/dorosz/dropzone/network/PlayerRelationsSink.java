package com.dorosz.dropzone.network;

import java.util.concurrent.atomic.AtomicLong;

import com.dorosz.dropzone.social.PlayerRelations;

public final class PlayerRelationsSink {
    private PlayerRelationsSink() {}

    private static volatile PlayerRelations.Snapshot latest = PlayerRelations.Snapshot.DEFAULT;
    private static final AtomicLong REVISION = new AtomicLong();

    public static void handle(PlayerRelationsPayload payload) {
        latest = payload.snapshot();
        REVISION.incrementAndGet();
    }

    public static PlayerRelations.Snapshot get() {
        return latest;
    }

    public static long revision() {
        return REVISION.get();
    }

    public static void clear() {
        latest = PlayerRelations.Snapshot.DEFAULT;
        REVISION.incrementAndGet();
    }
}
