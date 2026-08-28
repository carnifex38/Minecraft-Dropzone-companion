package com.dorosz.dropzone.network;

import java.util.function.Consumer;

public final class CompanionPathDebugSink {
    private CompanionPathDebugSink() {}

    private static volatile Consumer<CompanionPathDebugPayload> handler = payload -> {};

    public static void install(Consumer<CompanionPathDebugPayload> handler) {
        CompanionPathDebugSink.handler = handler;
    }

    public static void handle(CompanionPathDebugPayload payload) {
        handler.accept(payload);
    }
}
