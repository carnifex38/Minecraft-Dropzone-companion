package com.dorosz.dropzone.network;

import java.util.function.Consumer;

public final class OpenWorkSiteMarkerSink {
    private OpenWorkSiteMarkerSink() {}

    private static volatile Consumer<OpenWorkSiteMarkerPayload> handler = payload -> {};

    public static void install(Consumer<OpenWorkSiteMarkerPayload> handler) {
        OpenWorkSiteMarkerSink.handler = handler;
    }

    public static void handle(OpenWorkSiteMarkerPayload payload) {
        handler.accept(payload);
    }
}
