package com.dorosz.dropzone.social.conversation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class AdventureLog {
    public static final int CAPACITY = 16;
    public static final long MAX_AGE_TICKS = 48000L;
    public static final long MERGE_WINDOW_TICKS = 1200L;

    private final List<AdventureEvent> events = new ArrayList<>();
    private long nextId = 1L;

    public synchronized void record(
            AdventureEvent.Kind kind, int priority, String subject, Optional<UUID> subjectCompanion, long now, Collection<UUID> witnesses
    ) {
        for (AdventureEvent existing : this.events) {
            boolean sameStory = existing.kind() == kind
                    && existing.subject().equals(subject)
                    && existing.subjectCompanion().equals(subjectCompanion)
                    && now >= existing.tick()
                    && now - existing.tick() < MERGE_WINDOW_TICKS;
            if (sameStory) {
                existing.witnessSet().addAll(witnesses);
                existing.raisePriority(priority);
                return;
            }
        }
        AdventureEvent event = new AdventureEvent(this.nextId++, kind, priority, subject, subjectCompanion, now);
        event.witnessSet().addAll(witnesses);
        this.events.add(event);
        while (this.events.size() > CAPACITY) {
            this.events.remove(0);
        }
    }

    public synchronized Optional<AdventureEvent> bestFor(UUID teller, UUID hearer, long now) {
        return this.events.stream()
                .filter(event -> now >= event.tick() && now - event.tick() <= MAX_AGE_TICKS)
                .filter(event -> event.wasWitnessedBy(teller) && !event.wasWitnessedBy(hearer) && !event.wasToldTo(hearer))
                .filter(event -> event.subjectCompanion().map(subject -> !subject.equals(teller) && !subject.equals(hearer)).orElse(true))
                .max(Comparator.comparingInt(AdventureEvent::priority).thenComparingLong(AdventureEvent::tick));
    }

    public synchronized void markHeard(long eventId, Collection<UUID> hearers) {
        for (AdventureEvent event : this.events) {
            if (event.id() == eventId) {
                event.heardBySet().addAll(hearers);
            }
        }
    }

    public synchronized void markHeardByAbsentees(long eventId, Collection<UUID> present) {
        for (AdventureEvent event : this.events) {
            if (event.id() == eventId) {
                for (UUID companion : present) {
                    if (!event.wasWitnessedBy(companion)) {
                        event.heardBySet().add(companion);
                    }
                }
            }
        }
    }

    public synchronized int size() {
        return this.events.size();
    }
}
