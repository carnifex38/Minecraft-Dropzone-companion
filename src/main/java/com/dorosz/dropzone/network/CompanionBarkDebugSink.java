package com.dorosz.dropzone.network;

import java.util.function.Consumer;

public final class CompanionBarkDebugSink {
    private CompanionBarkDebugSink() {}

    private static volatile Consumer<CompanionBarkDebugPayload> handler = payload -> {};

    public static void install(Consumer<CompanionBarkDebugPayload> handler) {
        CompanionBarkDebugSink.handler = handler;
    }

    public static void handle(CompanionBarkDebugPayload payload) {
        handler.accept(payload);
    }
}
