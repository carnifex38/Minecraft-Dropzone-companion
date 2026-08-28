package com.dorosz.dropzone.homebase;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PendingAssignmentState {
    private PendingAssignmentState() {}

    public enum AssignmentType {
        HOME,
        CHEST
    }

    public record PendingAssignment(int companionEntityId, AssignmentType type) {}

    private static final Map<UUID, PendingAssignment> pending = new ConcurrentHashMap<>();

    public static void begin(UUID playerId, int companionEntityId, AssignmentType type) {
        pending.put(playerId, new PendingAssignment(companionEntityId, type));
    }

    public static Optional<PendingAssignment> consume(UUID playerId) {
        return Optional.ofNullable(pending.remove(playerId));
    }
}
