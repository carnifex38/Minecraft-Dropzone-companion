package com.dorosz.dropzone.growth.effect;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class MarkBoard {
    private static final int PRUNE_THRESHOLD = 64;

    private record Mark(UUID owner, double bonus, long expiresAt) {}

    private final Map<Integer, Mark> marks = new HashMap<>();

    public void mark(int targetId, UUID owner, double bonus, long now, int durationTicks) {
        if (this.marks.size() >= PRUNE_THRESHOLD) {
            this.prune(now);
        }
        Mark existing = this.marks.get(targetId);
        double strongest = existing != null && existing.owner().equals(owner) && existing.expiresAt() > now
                ? Math.max(existing.bonus(), bonus)
                : bonus;
        this.marks.put(targetId, new Mark(owner, strongest, now + durationTicks));
    }

    public double bonusFor(int targetId, UUID owner, long now) {
        if (this.marks.isEmpty()) {
            return 0.0D;
        }
        Mark mark = this.marks.get(targetId);
        if (mark == null || !mark.owner().equals(owner)) {
            return 0.0D;
        }
        if (mark.expiresAt() <= now) {
            this.marks.remove(targetId);
            return 0.0D;
        }
        return mark.bonus();
    }

    public void clearTarget(int targetId) {
        this.marks.remove(targetId);
    }

    public void prune(long now) {
        this.marks.values().removeIf(mark -> mark.expiresAt() <= now);
    }

    public int size() {
        return this.marks.size();
    }

    public void clear() {
        this.marks.clear();
    }
}
