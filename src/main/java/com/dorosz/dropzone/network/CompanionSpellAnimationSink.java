package com.dorosz.dropzone.network;

import java.util.function.Consumer;

public final class CompanionSpellAnimationSink {
    private CompanionSpellAnimationSink() {}

    private static volatile Consumer<CompanionSpellAnimationPayload> handler = payload -> {};

    public static void install(Consumer<CompanionSpellAnimationPayload> handler) {
        CompanionSpellAnimationSink.handler = handler;
    }

    public static void handle(CompanionSpellAnimationPayload payload) {
        handler.accept(payload);
    }
}
