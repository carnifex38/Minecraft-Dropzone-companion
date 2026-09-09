package com.dorosz.dropzone.chat;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerPlayer;

public final class ConversationState {
    private static final long STICKY_WINDOW_TICKS = 600L;

    private static final Map<UUID, Entry> LAST_ADDRESSEE = new ConcurrentHashMap<>();

    private ConversationState() {
    }

    public static void remember(ServerPlayer player, CompanionEntity companion, long gameTime) {
        LAST_ADDRESSEE.put(player.getUUID(), new Entry(companion.getUUID(), gameTime));
    }

    public static Optional<CompanionEntity> resolveSticky(ServerPlayer player, long gameTime) {
        Entry entry = LAST_ADDRESSEE.get(player.getUUID());
        if (entry == null || gameTime - entry.lastInteractionTick() > STICKY_WINDOW_TICKS) {
            return Optional.empty();
        }
        return NearbyCompanionResolver.ownedNearby(player).stream()
                .filter(companion -> companion.getUUID().equals(entry.companionId()))
                .findFirst();
    }

    public static Optional<CompanionEntity> resolveAddressee(ServerPlayer player, long gameTime) {
        return resolveSticky(player, gameTime).or(() -> NearbyCompanionResolver.nearest(player));
    }

    public static void clear(UUID playerId) {
        LAST_ADDRESSEE.remove(playerId);
    }

    public static void clearAll() {
        LAST_ADDRESSEE.clear();
    }

    private record Entry(UUID companionId, long lastInteractionTick) {
    }
}
