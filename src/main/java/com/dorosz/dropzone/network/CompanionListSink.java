package com.dorosz.dropzone.network;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public final class CompanionListSink {
    private CompanionListSink() {}

    private static volatile List<CompanionListPayload.Entry> latest = List.of();
    private static final AtomicLong REVISION = new AtomicLong();

    public static void handle(CompanionListPayload payload) {
        latest = payload.entries();
        REVISION.incrementAndGet();
    }

    public static List<CompanionListPayload.Entry> get() {
        return latest;
    }

    public static long revision() {
        return REVISION.get();
    }

    public static void clear() {
        latest = List.of();
    }
}
