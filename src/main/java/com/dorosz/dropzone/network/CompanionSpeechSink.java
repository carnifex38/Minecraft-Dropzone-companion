package com.dorosz.dropzone.network;

import java.util.function.Consumer;

public final class CompanionSpeechSink {
    private CompanionSpeechSink() {}

    private static volatile Consumer<CompanionSpeechPayload> handler = payload -> {};

    public static void install(Consumer<CompanionSpeechPayload> handler) {
        CompanionSpeechSink.handler = handler;
    }

    public static void handle(CompanionSpeechPayload payload) {
        handler.accept(payload);
    }
}
