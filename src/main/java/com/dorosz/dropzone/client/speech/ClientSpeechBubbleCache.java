package com.dorosz.dropzone.client.speech;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.network.CompanionSpeechPayload;

import net.minecraft.Util;

public final class ClientSpeechBubbleCache {
    private static final int MAX_QUEUED_LINES = 5;
    private static final long FADE_IN_MS = 150L;
    private static final long FADE_OUT_MS = 300L;
    private static final long BASE_HOLD_MS = 1800L;
    private static final long MAX_HOLD_MS = 6500L;
    private static final long PER_CHARACTER_HOLD_MS = 50L;

    private ClientSpeechBubbleCache() {}

    private record Entry(String line, long startedAtMs, long holdMs, List<String> queue) {
        static Entry fresh(String line, long now, List<String> queue) {
            long holdMs = Math.min(MAX_HOLD_MS, BASE_HOLD_MS + line.length() * PER_CHARACTER_HOLD_MS);
            return new Entry(line, now, holdMs, queue);
        }

        boolean isFinished(long now) {
            return now - this.startedAtMs >= FADE_IN_MS + this.holdMs + FADE_OUT_MS;
        }
    }

    private static final Map<Integer, Entry> ENTRIES = new ConcurrentHashMap<>();

    public static void handle(CompanionSpeechPayload payload) {
        long now = Util.getMillis();
        ENTRIES.compute(payload.entityId(), (id, existing) -> {
            if (existing == null || existing.isFinished(now)) {
                return Entry.fresh(payload.line(), now, List.of());
            }
            List<String> updatedQueue = new ArrayList<>(existing.queue());
            updatedQueue.add(payload.line());
            while (updatedQueue.size() > MAX_QUEUED_LINES) {
                updatedQueue.remove(0);
            }
            return new Entry(existing.line(), existing.startedAtMs(), existing.holdMs(), List.copyOf(updatedQueue));
        });
    }

    public record Active(String line, float alpha) {}

    public static Optional<Active> activeFor(int entityId) {
        long now = Util.getMillis();
        Entry entry = ENTRIES.compute(entityId, (id, existing) -> {
            if (existing == null) {
                return null;
            }
            if (!existing.isFinished(now)) {
                return existing;
            }
            if (existing.queue().isEmpty()) {
                return null;
            }
            List<String> remaining = List.copyOf(existing.queue().subList(1, existing.queue().size()));
            return Entry.fresh(existing.queue().get(0), now, remaining);
        });
        if (entry == null) {
            return Optional.empty();
        }
        return Optional.of(new Active(entry.line(), alphaFor(entry, now)));
    }

    private static float alphaFor(Entry entry, long now) {
        long elapsed = now - entry.startedAtMs();
        if (elapsed < FADE_IN_MS) {
            return Math.max(0.0F, (float) elapsed / FADE_IN_MS);
        }
        if (elapsed < FADE_IN_MS + entry.holdMs()) {
            return 1.0F;
        }
        long fadeOutElapsed = elapsed - FADE_IN_MS - entry.holdMs();
        return Math.max(0.0F, 1.0F - (float) fadeOutElapsed / FADE_OUT_MS);
    }

    public static void clear(int entityId) {
        ENTRIES.remove(entityId);
    }

    public interface Visitor {
        void accept(int entityId, String line, float alpha);
    }

    public static void forEachActive(Visitor visitor) {
        for (Integer entityId : ENTRIES.keySet()) {
            activeFor(entityId).ifPresent(active -> visitor.accept(entityId, active.line(), active.alpha()));
        }
    }
}
