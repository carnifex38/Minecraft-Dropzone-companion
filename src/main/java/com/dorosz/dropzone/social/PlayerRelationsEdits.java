package com.dorosz.dropzone.social;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.network.EditPlayerRelationsPayload;
import com.dorosz.dropzone.network.PlayerRelationsPayload;
import com.mojang.authlib.GameProfile;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PlayerRelationsEdits {
    private PlayerRelationsEdits() {}

    public static void apply(ServerPlayer player, EditPlayerRelationsPayload payload) {
        PlayerRelations relations = PlayerRelations.get(player.server);
        UUID owner = player.getUUID();
        switch (payload.operation()) {
            case SET_PROTECT_FROM_OWNER -> relations.setProtectFromOwner(owner, payload.flag());
            case REMOVE -> relations.remove(owner, payload.playerId());
            case ADD_ALLY -> add(player, relations, PlayerRelations.Kind.ALLY, payload.name());
            case ADD_ENEMY -> add(player, relations, PlayerRelations.Kind.ENEMY, payload.name());
        }
        sendSnapshot(player);
    }

    public static void sendSnapshot(ServerPlayer player) {
        if (!player.connection.hasChannel(PlayerRelationsPayload.TYPE)) {
            return;
        }
        PacketDistributor.sendToPlayer(player, new PlayerRelationsPayload(PlayerRelations.get(player.server).snapshot(player.getUUID())));
    }

    private static void add(ServerPlayer player, PlayerRelations relations, PlayerRelations.Kind kind, String typedName) {
        String name = typedName.trim();
        Optional<GameProfile> profile = name.isEmpty() || name.length() > PlayerRelations.MAX_NAME_LENGTH
                ? Optional.empty()
                : resolve(player.server, name);
        if (profile.isEmpty()) {
            player.displayClientMessage(Component.translatable("dropzone.message.relations.unknown_player", name), true);
            return;
        }
        switch (relations.add(player.getUUID(), kind, profile.get().getId(), profile.get().getName())) {
            case IS_OWNER -> player.displayClientMessage(Component.translatable("dropzone.message.relations.cannot_add_self"), true);
            case LIST_FULL -> player.displayClientMessage(
                    Component.translatable("dropzone.message.relations.list_full", PlayerRelations.MAX_PLAYERS_PER_LIST), true);
            case ADDED -> {
            }
        }
    }

    private static Optional<GameProfile> resolve(MinecraftServer server, String name) {
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            return Optional.of(online.getGameProfile());
        }
        GameProfileCache cache = server.getProfileCache();
        return cache == null ? Optional.empty() : cache.get(name);
    }
}
