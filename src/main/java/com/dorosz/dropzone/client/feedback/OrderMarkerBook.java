package com.dorosz.dropzone.client.feedback;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import com.dorosz.dropzone.homebase.PartyFeedbackKind;

public final class OrderMarkerBook<P> {
    public record Entry<P>(PartyFeedbackKind kind, Set<Integer> companionIds, long startedAtTick, P payload) {}

    private final List<Entry<P>> entries = new ArrayList<>();

    public void place(PartyFeedbackKind kind, Collection<Integer> companionIds, P payload, long nowTick) {
        Set<Integer> commanded = Set.copyOf(companionIds);
        this.entries.removeIf(older -> commanded.containsAll(older.companionIds()));
        if (kind != PartyFeedbackKind.RELEASE && !commanded.isEmpty()) {
            this.entries.add(new Entry<>(kind, commanded, nowTick, payload));
        }
    }

    public List<Entry<P>> active(long nowTick) {
        this.entries.removeIf(entry -> OrderMarkerTimeline.hasExpired(entry.kind(), nowTick - entry.startedAtTick()));
        return List.copyOf(this.entries);
    }

    public void clear() {
        this.entries.clear();
    }
}
