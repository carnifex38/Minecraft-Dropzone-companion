package com.dorosz.dropzone.network;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

public final class CompanionMiningDebugSink {
    private CompanionMiningDebugSink() {}

    private static volatile Consumer<CompanionMiningDebugPayload> handler = payload -> {};
    private static volatile IntConsumer clearHandler = entityId -> {};

    public static void install(Consumer<CompanionMiningDebugPayload> handler, IntConsumer clearHandler) {
        CompanionMiningDebugSink.handler = handler;
        CompanionMiningDebugSink.clearHandler = clearHandler;
    }

    public static void handle(CompanionMiningDebugPayload payload) {
        handler.accept(payload);
    }

    public static void clear(CompanionMiningDebugClearPayload payload) {
        clearHandler.accept(payload.entityId());
    }
}
