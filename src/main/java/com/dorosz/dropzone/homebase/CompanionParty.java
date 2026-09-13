package com.dorosz.dropzone.homebase;

import java.util.Map;
import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class CompanionParty {
    public static final int MAX_FOLLOWERS = 3;

    private CompanionParty() {}

    public static int followerCount(MinecraftServer server, UUID ownerId) {
        int count = 0;
        for (Map.Entry<UUID, CompanionRegistry.Entry> entry : CompanionRegistry.ownedBy(server, ownerId).entrySet()) {
            if (modeOf(server, entry.getKey(), entry.getValue()) == CompanionMode.FOLLOW) {
                count++;
            }
        }
        return count;
    }

    public static boolean hasRoomFor(MinecraftServer server, UUID ownerId, UUID companionId) {
        CompanionRegistry.Entry entry = CompanionRegistry.ownedBy(server, ownerId).get(companionId);
        if (entry != null && modeOf(server, companionId, entry) == CompanionMode.FOLLOW) {
            return true;
        }
        return followerCount(server, ownerId) < MAX_FOLLOWERS;
    }

    public static boolean tryJoin(CompanionEntity companion, ServerPlayer owner) {
        if (companion.getMode() == CompanionMode.FOLLOW) {
            return true;
        }
        MinecraftServer server = owner.getServer();
        if (server != null && followerCount(server, owner.getUUID()) >= MAX_FOLLOWERS) {
            companion.resyncMode();
            return false;
        }
        companion.setMode(CompanionMode.FOLLOW);
        return true;
    }

    public static Component partyFullMessage(MinecraftServer server, ServerPlayer owner) {
        return Component.translatable("dropzone.message.party_full", followerCount(server, owner.getUUID()), MAX_FOLLOWERS);
    }

    private static CompanionMode modeOf(MinecraftServer server, UUID companionId, CompanionRegistry.Entry entry) {
        CompanionEntity loaded = CompanionRegistry.tryGetLoaded(server, companionId);
        return loaded != null ? loaded.getMode() : entry.mode();
    }
}
