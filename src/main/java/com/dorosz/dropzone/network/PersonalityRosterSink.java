package com.dorosz.dropzone.network;

import java.util.List;

public final class PersonalityRosterSink {
    private PersonalityRosterSink() {}

    private static volatile List<PersonalityRosterPayload.Entry> latest = List.of();

    public static void handle(PersonalityRosterPayload payload) {
        latest = payload.entries();
    }

    public static List<PersonalityRosterPayload.Entry> get() {
        return latest;
    }

    public static void clear() {
        latest = List.of();
    }
}
