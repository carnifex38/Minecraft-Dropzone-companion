package com.dorosz.dropzone.homebase;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class PendingAssignmentState {
    private PendingAssignmentState() {}

    public enum AssignmentType {
        HOME,
        CHEST
    }

    public record PendingAssignment(UUID companionId, AssignmentType type, long expiresAtTick) {}

    private static final int ASSIGNMENT_TIMEOUT_TICKS = 20 * 120;
    private static final Map<UUID, PendingAssignment> pending = new HashMap<>();

    public static void begin(UUID playerId, UUID companionId, AssignmentType type, long currentTick) {
        pending.put(playerId, new PendingAssignment(companionId, type, currentTick + ASSIGNMENT_TIMEOUT_TICKS));
    }

    public static Optional<PendingAssignment> get(UUID playerId, long currentTick) {
        PendingAssignment assignment = pending.get(playerId);
        if (assignment != null && currentTick >= assignment.expiresAtTick()) {
            pending.remove(playerId);
            return Optional.empty();
        }
        return Optional.ofNullable(assignment);
    }

    public static void complete(UUID playerId, PendingAssignment assignment) {
        pending.remove(playerId, assignment);
    }

    public static void cancel(UUID playerId) {
        pending.remove(playerId);
    }
}
