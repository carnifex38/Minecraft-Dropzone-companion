package com.dorosz.dropzone.homebase;

import java.util.Map;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class DefeatRecoveryNotices {
    private DefeatRecoveryNotices() {}

    private static final int CHECK_INTERVAL_TICKS = 20;

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % CHECK_INTERVAL_TICKS == 0) {
            tellOwnersWhoseCompanionsAreReady(event.getServer());
        }
    }

    public static void tellOwnersWhoseCompanionsAreReady(MinecraftServer server) {
        long gameTime = server.overworld().getGameTime();
        for (Map.Entry<UUID, CompanionRegistry.Entry> owed : CompanionRegistry.owedAReadyNotice(server).entrySet()) {
            CompanionRegistry.Entry entry = owed.getValue();
            if (!entry.awayRecovering()) {
                CompanionRegistry.readyNoticeGiven(server, owed.getKey());
                continue;
            }
            ServerPlayer owner = server.getPlayerList().getPlayer(entry.ownerUUID());
            if (gameTime < entry.summonReadyAt() || owner == null) {
                continue;
            }
            owner.displayClientMessage(DefeatMessages.readyToSummon(Component.literal(entry.name())), false);
            CompanionRegistry.readyNoticeGiven(server, owed.getKey());
        }
    }
}
