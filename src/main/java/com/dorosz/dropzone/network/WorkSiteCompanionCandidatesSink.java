package com.dorosz.dropzone.network;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import net.minecraft.core.BlockPos;

public final class WorkSiteCompanionCandidatesSink {
    private WorkSiteCompanionCandidatesSink() {}

    private static final Map<BlockPos, List<WorkSiteCompanionCandidatesPayload.Option>> BY_SITE = new ConcurrentHashMap<>();
    private static final AtomicLong REVISION = new AtomicLong();

    public static void handle(WorkSiteCompanionCandidatesPayload payload) {
        BY_SITE.put(payload.pos().immutable(), payload.options());
        REVISION.incrementAndGet();
    }

    public static List<WorkSiteCompanionCandidatesPayload.Option> get(BlockPos pos) {
        return BY_SITE.get(pos);
    }

    public static void remove(BlockPos pos) {
        BY_SITE.remove(pos);
    }

    public static long revision() {
        return REVISION.get();
    }

    public static void clear() {
        BY_SITE.clear();
    }
}
