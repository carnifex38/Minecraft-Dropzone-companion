package com.dorosz.dropzone.network;

import java.util.function.Consumer;

public final class CompanionWeaponSwingSink {
    private CompanionWeaponSwingSink() {}

    private static volatile Consumer<CompanionWeaponSwingPayload> handler = payload -> {};

    public static void install(Consumer<CompanionWeaponSwingPayload> handler) {
        CompanionWeaponSwingSink.handler = handler;
    }

    public static void handle(CompanionWeaponSwingPayload payload) {
        handler.accept(payload);
    }
}
