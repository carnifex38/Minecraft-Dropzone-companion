package com.dorosz.dropzone.social;

import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.neoforged.bus.api.Event;

public class RelationshipTierChangeEvent extends Event {
    private final CompanionEntity companion;
    private final UUID playerId;
    private final RelationshipTier oldTier;
    private final RelationshipTier newTier;

    public RelationshipTierChangeEvent(CompanionEntity companion, UUID playerId, RelationshipTier oldTier, RelationshipTier newTier) {
        this.companion = companion;
        this.playerId = playerId;
        this.oldTier = oldTier;
        this.newTier = newTier;
    }

    public CompanionEntity companion() {
        return this.companion;
    }

    public UUID playerId() {
        return this.playerId;
    }

    public RelationshipTier oldTier() {
        return this.oldTier;
    }

    public RelationshipTier newTier() {
        return this.newTier;
    }
}
