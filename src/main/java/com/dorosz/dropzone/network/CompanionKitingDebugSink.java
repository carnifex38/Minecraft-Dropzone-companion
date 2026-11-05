package com.dorosz.dropzone.network;

import java.util.function.Consumer;

public final class CompanionKitingDebugSink {
    private CompanionKitingDebugSink() {}

    private static volatile Consumer<CompanionKitingDebugPayload> handler = payload -> {};

    public static void install(Consumer<CompanionKitingDebugPayload> handler) {
        CompanionKitingDebugSink.handler = handler;
    }

    public static void handle(CompanionKitingDebugPayload payload) {
        handler.accept(payload);
    }
}
