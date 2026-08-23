package com.dorosz.dropzone.homebase;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which companion (by entity id), and for WHAT (Home position or Base Chest position),
 * each player is currently mid-way through assigning via their next shift-right-click - a
 * generalization of the original chest-only ChestAssignmentState once Peter asked for "Set Home"
 * to work the same shift-right-click way "Assign Base Chest" already did (both are now the same
 * underlying interaction shape, differing only in what counts as a valid target block and what
 * happens on a successful click - see BlockAssignmentListener). Genuinely new territory for this
 * mod (confirmed during M1 planning via exhaustive grep: no per-player transient-state pattern
 * existed anywhere, and no NeoForge AttachmentType/capability usage either). Styled after
 * DebugSettings' own "plain in-memory static holder, not persisted" shape, but keyed per-player
 * instead of mod-wide - two players could each be assigning something for their own companion at
 * the same time.
 *
 * A ConcurrentHashMap, not a plain HashMap, since begin()/consume() can both be called from the
 * server's network-payload-handling thread for different players concurrently.
 *
 * Not cleaned up on player disconnect - a stale entry for a player who logs out mid-assignment
 * just lingers harmlessly (bounded by concurrent player count, and consume() removes it the
 * instant that player DOES complete or is looked up again), an accepted trade-off rather than an
 * oversight. BlockAssignmentListener is the only other consumer of this class.
 */
public final class PendingAssignmentState {
    private PendingAssignmentState() {}

    public enum AssignmentType {
        HOME,
        CHEST
    }

    public record PendingAssignment(int companionEntityId, AssignmentType type) {}

    private static final Map<UUID, PendingAssignment> pending = new ConcurrentHashMap<>();

    /** Marks playerId as now waiting to assign `type` for the companion with the given entity
     *  id - overwrites any previous pending assignment for that player (starting a new
     *  assignment implicitly abandons an old, never-completed one, home-or-chest either way). */
    public static void begin(UUID playerId, int companionEntityId, AssignmentType type) {
        pending.put(playerId, new PendingAssignment(companionEntityId, type));
    }

    /** Removes and returns playerId's pending assignment, if any - "consume" rather than a plain
     *  getter since a successful right-click should end assignment mode, not leave it armed for
     *  every subsequent shift-right-click on every block forever. */
    public static Optional<PendingAssignment> consume(UUID playerId) {
        return Optional.ofNullable(pending.remove(playerId));
    }
}
