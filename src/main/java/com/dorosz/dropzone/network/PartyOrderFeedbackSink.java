package com.dorosz.dropzone.network;

import java.util.function.Consumer;

public final class PartyOrderFeedbackSink {
    private PartyOrderFeedbackSink() {}

    private static volatile Consumer<PartyOrderFeedbackPayload> handler = payload -> {};

    public static void install(Consumer<PartyOrderFeedbackPayload> handler) {
        PartyOrderFeedbackSink.handler = handler;
    }

    public static void handle(PartyOrderFeedbackPayload payload) {
        handler.accept(payload);
    }
}
