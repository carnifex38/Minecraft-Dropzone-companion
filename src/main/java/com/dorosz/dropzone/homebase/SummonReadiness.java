package com.dorosz.dropzone.homebase;

import com.dorosz.dropzone.config.DropzoneServerConfig;
import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.DefeatRecovery;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class SummonReadiness {
    private SummonReadiness() {}

    public static long ticksUntilSummon(MinecraftServer server, UUID companionId) {
        long gameTime = server.overworld().getGameTime();
        CompanionEntity loaded = CompanionRegistry.tryGetLoaded(server, companionId);
        if (loaded != null) {
            return DefeatRecovery.ticksUntilSummon(loaded.summonReadyAt(), gameTime);
        }
        CompanionRegistry.Entry entry = CompanionRegistry.entryOf(server, companionId);
        return entry == null ? 0L : DefeatRecovery.ticksUntilSummon(entry.summonReadyAt(), gameTime);
    }

    public static boolean refuseWhereTheServerForbidsIt(MinecraftServer server, ServerPlayer requester, UUID companionId) {
        if (DropzoneServerConfig.allowsSummon()) {
            return false;
        }
        CompanionRegistry.Entry entry = CompanionRegistry.entryOf(server, companionId);
        if (entry == null || !entry.ownerUUID().equals(requester.getUUID()) || entry.awayRecovering()) {
            return false;
        }
        requester.displayClientMessage(Component.translatable("dropzone.message.server.summon_off"), false);
        return true;
    }

    public static boolean refuseWhileRecovering(MinecraftServer server, ServerPlayer requester, UUID companionId) {
        CompanionRegistry.Entry entry = CompanionRegistry.entryOf(server, companionId);
        if (entry == null || !entry.ownerUUID().equals(requester.getUUID())) {
            return false;
        }
        long ticksLeft = ticksUntilSummon(server, companionId);
        if (ticksLeft <= 0L) {
            return false;
        }
        CompanionEntity loaded = CompanionRegistry.tryGetLoaded(server, companionId);
        Component name = loaded != null ? loaded.getName() : Component.literal(entry.name());
        requester.displayClientMessage(DefeatMessages.stillRecovering(name, ticksLeft), false);
        return true;
    }
}
