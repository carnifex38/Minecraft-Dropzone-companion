package com.dorosz.dropzone.ai.combat;

import java.util.Optional;
import java.util.UUID;

public final class CompanionAttackOrder {
    private UUID targetId;
    private long expiresAtTick;

    public void issue(UUID targetId, long expiresAtTick) {
        this.targetId = targetId;
        this.expiresAtTick = expiresAtTick;
    }

    public boolean isActive(long now) {
        return this.targetId != null && now < this.expiresAtTick;
    }

    public Optional<UUID> targetId() {
        return Optional.ofNullable(this.targetId);
    }

    public void clear() {
        this.targetId = null;
        this.expiresAtTick = 0L;
    }
}
