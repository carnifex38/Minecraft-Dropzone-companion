package com.dorosz.dropzone.network;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

public final class CompanionFishingHookSink {
    private CompanionFishingHookSink() {}

    private static volatile Consumer<CompanionFishingHookPayload> handler = payload -> {};
    private static volatile IntConsumer clearHandler = entityId -> {};

    public static void install(Consumer<CompanionFishingHookPayload> handler, IntConsumer clearHandler) {
        CompanionFishingHookSink.handler = handler;
        CompanionFishingHookSink.clearHandler = clearHandler;
    }

    public static void handle(CompanionFishingHookPayload payload) {
        handler.accept(payload);
    }

    public static void clear(CompanionFishingHookClearPayload payload) {
        clearHandler.accept(payload.entityId());
    }
}
