package com.dorosz.dropzone.network;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

public final class CompanionPathDebugSink {
    private CompanionPathDebugSink() {}

    private static volatile Consumer<CompanionPathDebugPayload> handler = payload -> {};
    private static volatile IntConsumer clearHandler = entityId -> {};

    public static void install(Consumer<CompanionPathDebugPayload> handler, IntConsumer clearHandler) {
        CompanionPathDebugSink.handler = handler;
        CompanionPathDebugSink.clearHandler = clearHandler;
    }

    public static void handle(CompanionPathDebugPayload payload) {
        handler.accept(payload);
    }

    public static void clear(CompanionPathDebugClearPayload payload) {
        clearHandler.accept(payload.entityId());
    }
}
