package com.dorosz.dropzone;

import java.util.UUID;

import com.dorosz.dropzone.network.CompanionMiningDebugClearPayload;
import com.dorosz.dropzone.network.CompanionPathDebugClearPayload;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class DebugLifecycleListener {
    private DebugLifecycleListener() {}

    @SubscribeEvent
    static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        DebugSettings.disablePathDebug(event.getEntity().getUUID());
        DebugSettings.disableMiningDebug(event.getEntity().getUUID());
        DebugSettings.disableBarkDebug(event.getEntity().getUUID());
        DebugSettings.disableKitingDebug(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 0) {
            return;
        }
        for (UUID playerId : DebugSettings.pathDebugViewers()) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(playerId);
            if (player == null) {
                DebugSettings.disablePathDebug(playerId);
            } else if (!player.createCommandSourceStack().hasPermission(2)) {
                DebugSettings.disablePathDebug(playerId);
                PacketDistributor.sendToPlayer(
                        player,
                        new CompanionPathDebugClearPayload(CompanionPathDebugClearPayload.ALL_ENTITIES)
                );
            }
        }
        for (UUID playerId : DebugSettings.miningDebugViewers()) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(playerId);
            if (player == null) {
                DebugSettings.disableMiningDebug(playerId);
            } else if (!player.createCommandSourceStack().hasPermission(2)) {
                DebugSettings.disableMiningDebug(playerId);
                PacketDistributor.sendToPlayer(
                        player,
                        new CompanionMiningDebugClearPayload(CompanionMiningDebugClearPayload.ALL_ENTITIES)
                );
            }
        }
        for (UUID playerId : DebugSettings.barkDebugViewers()) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(playerId);
            if (player == null || !player.createCommandSourceStack().hasPermission(2)) {
                DebugSettings.disableBarkDebug(playerId);
            }
        }
        for (UUID playerId : DebugSettings.kitingDebugViewers()) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(playerId);
            if (player == null || !player.createCommandSourceStack().hasPermission(2)) {
                DebugSettings.disableKitingDebug(playerId);
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        DebugSettings.clearPathDebugViewers();
        DebugSettings.clearMiningDebugViewers();
        DebugSettings.clearBarkDebugViewers();
        DebugSettings.clearKitingDebugViewers();
    }
}
