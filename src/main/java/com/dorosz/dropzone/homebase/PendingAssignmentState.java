package com.dorosz.dropzone.homebase;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public final class PendingAssignmentState {
    private PendingAssignmentState() {}

    public enum AssignmentType {
        HOME,
        CHEST,
        WORK_MARKER_CREATE,
        WORK_MARKER_LINK
    }

    public enum LookupStatus {
        NONE,
        ACTIVE,
        EXPIRED,
        DIMENSION_CHANGED
    }

    public record PendingAssignment(
            UUID companionId,
            AssignmentType type,
            ResourceKey<Level> playerDimension,
            long expiresAtTick,
            @Nullable WorkJob job
    ) {}

    public record LookupResult(Optional<PendingAssignment> assignment, LookupStatus status) {}

    private static final int ASSIGNMENT_TIMEOUT_TICKS = 20 * 120;
    private static final Map<UUID, PendingAssignment> pending = new HashMap<>();

    public static Optional<PendingAssignment> begin(
            UUID playerId,
            UUID companionId,
            AssignmentType type,
            ResourceKey<Level> playerDimension,
            long currentTick
    ) {
        return begin(playerId, companionId, type, playerDimension, currentTick, null);
    }

    public static Optional<PendingAssignment> begin(
            UUID playerId,
            UUID companionId,
            AssignmentType type,
            ResourceKey<Level> playerDimension,
            long currentTick,
            @Nullable WorkJob job
    ) {
        return Optional.ofNullable(pending.put(
                playerId,
                new PendingAssignment(companionId, type, playerDimension, currentTick + ASSIGNMENT_TIMEOUT_TICKS, job)
        ));
    }

    public static LookupResult lookup(UUID playerId, ResourceKey<Level> playerDimension, long currentTick) {
        PendingAssignment assignment = pending.get(playerId);
        if (assignment == null) {
            return new LookupResult(Optional.empty(), LookupStatus.NONE);
        }
        if (currentTick >= assignment.expiresAtTick()) {
            pending.remove(playerId);
            return new LookupResult(Optional.empty(), LookupStatus.EXPIRED);
        }
        if (!assignment.playerDimension().equals(playerDimension)) {
            pending.remove(playerId);
            return new LookupResult(Optional.empty(), LookupStatus.DIMENSION_CHANGED);
        }
        return new LookupResult(Optional.of(assignment), LookupStatus.ACTIVE);
    }

    public static void complete(UUID playerId, PendingAssignment assignment) {
        pending.remove(playerId, assignment);
    }

    public static Optional<PendingAssignment> cancel(UUID playerId) {
        return Optional.ofNullable(pending.remove(playerId));
    }

    public static Set<UUID> cancelForCompanion(UUID companionId) {
        Set<UUID> canceledPlayers = new HashSet<>();
        pending.entrySet().removeIf(entry -> {
            if (!entry.getValue().companionId().equals(companionId)) {
                return false;
            }
            canceledPlayers.add(entry.getKey());
            return true;
        });
        return canceledPlayers;
    }

    public static Set<UUID> cancelExpired(long currentTick) {
        Set<UUID> canceledPlayers = new HashSet<>();
        pending.entrySet().removeIf(entry -> {
            if (currentTick < entry.getValue().expiresAtTick()) {
                return false;
            }
            canceledPlayers.add(entry.getKey());
            return true;
        });
        return canceledPlayers;
    }

    public static void clear() {
        pending.clear();
    }
}
