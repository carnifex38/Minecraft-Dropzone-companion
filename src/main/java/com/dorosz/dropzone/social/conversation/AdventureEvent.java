package com.dorosz.dropzone.social.conversation;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class AdventureEvent {
    public enum Kind {
        PLACE,
        FALL,
        SCARE,
        VOW
    }

    private final long id;
    private final Kind kind;
    private int priority;
    private final String subject;
    private final Optional<UUID> subjectCompanion;
    private final long tick;
    private final Set<UUID> witnesses = new HashSet<>();
    private final Set<UUID> heardBy = new HashSet<>();

    AdventureEvent(long id, Kind kind, int priority, String subject, Optional<UUID> subjectCompanion, long tick) {
        this.id = id;
        this.kind = kind;
        this.priority = priority;
        this.subject = subject;
        this.subjectCompanion = subjectCompanion;
        this.tick = tick;
    }

    public long id() {
        return this.id;
    }

    public Kind kind() {
        return this.kind;
    }

    public int priority() {
        return this.priority;
    }

    void raisePriority(int other) {
        this.priority = Math.max(this.priority, other);
    }

    public String subject() {
        return this.subject;
    }

    public Optional<UUID> subjectCompanion() {
        return this.subjectCompanion;
    }

    public long tick() {
        return this.tick;
    }

    Set<UUID> witnessSet() {
        return this.witnesses;
    }

    Set<UUID> heardBySet() {
        return this.heardBy;
    }

    public boolean wasWitnessedBy(UUID companion) {
        return this.witnesses.contains(companion);
    }

    public boolean wasToldTo(UUID companion) {
        return this.heardBy.contains(companion);
    }
}
