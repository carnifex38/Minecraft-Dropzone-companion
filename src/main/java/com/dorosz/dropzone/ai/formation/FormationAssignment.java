package com.dorosz.dropzone.ai.formation;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.CompanionRegistry;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class FormationAssignment {
    private FormationAssignment() {}

    public enum Result { ASSIGNED, SWAPPED, CLEARED, NOT_LOADED, NOT_OWNER, INVALID_SLOT }

    public static Result apply(MinecraftServer server, ServerPlayer requester, UUID companionId, int col, int row) {
        CompanionEntity companion = CompanionRegistry.tryGetLoaded(server, companionId);
        if (companion == null) {
            return Result.NOT_LOADED;
        }
        if (!requester.getUUID().equals(companion.getOwnerUUID())) {
            return Result.NOT_OWNER;
        }
        if (col == 0 && row == 0) {
            companion.setManualFormationSlot(null);
            return Result.CLEARED;
        }
        Optional<FormationSlot> requested = FormationSlot.of(col, row);
        if (requested.isEmpty()) {
            return Result.INVALID_SLOT;
        }
        FormationSlot slot = requested.get();
        Optional<FormationSlot> previous = companion.getManualFormationSlot();
        if (previous.isPresent() && previous.get().equals(slot)) {
            return Result.ASSIGNED;
        }
        Result result = Result.ASSIGNED;
        for (UUID otherId : CompanionRegistry.ownedBy(server, requester.getUUID()).keySet()) {
            if (otherId.equals(companionId)) {
                continue;
            }
            CompanionEntity other = CompanionRegistry.tryGetLoaded(server, otherId);
            if (other != null && other.getManualFormationSlot().filter(slot::equals).isPresent()) {
                other.setManualFormationSlot(previous.orElse(null));
                result = Result.SWAPPED;
            }
        }
        companion.setManualFormationSlot(slot);
        return result;
    }
}
